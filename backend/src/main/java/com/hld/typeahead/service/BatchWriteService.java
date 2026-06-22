package com.hld.typeahead.service;

import com.hld.typeahead.cache.DistributedCacheService;
import com.hld.typeahead.model.SearchQuery;
import com.hld.typeahead.repository.SearchQueryRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class BatchWriteService {

    private static final Logger log = LoggerFactory.getLogger(BatchWriteService.class);

    private final SearchQueryRepository repository;
    private final DistributedCacheService cacheService;
    private final TrendingService trendingService;
    private final MetricsService metricsService;
    private final QueryNormalizer normalizer;
    private final double decayHalfLifeHours;
    private final int maxBufferSize;

    private final ConcurrentHashMap<String, PendingSearch> buffer = new ConcurrentHashMap<>();
    private final AtomicLong totalBufferedEvents = new AtomicLong();

    public BatchWriteService(
            SearchQueryRepository repository,
            DistributedCacheService cacheService,
            TrendingService trendingService,
            MetricsService metricsService,
            QueryNormalizer normalizer,
            @Value("${app.ranking.decay-half-life-hours:24}") double decayHalfLifeHours,
            @Value("${app.batch.max-buffer-size:500}") int maxBufferSize) {
        this.repository = repository;
        this.cacheService = cacheService;
        this.trendingService = trendingService;
        this.metricsService = metricsService;
        this.normalizer = normalizer;
        this.decayHalfLifeHours = decayHalfLifeHours;
        this.maxBufferSize = maxBufferSize;
    }

    public void bufferSearch(String normalizedQuery, String displayQuery) {
        buffer.compute(normalizedQuery, (key, existing) -> {
            if (existing == null) {
                return new PendingSearch(displayQuery, 1);
            }
            existing.increment();
            return existing;
        });
        totalBufferedEvents.incrementAndGet();
        metricsService.recordBufferedSearch();

        if (buffer.size() >= maxBufferSize) {
            flushBuffer("max-buffer-size");
        }
    }

    @Scheduled(fixedDelayString = "${app.batch.flush-interval-ms:5000}")
    public void scheduledFlush() {
        if (!buffer.isEmpty()) {
            flushBuffer("scheduled");
        }
    }

    @PreDestroy
    public void flushOnShutdown() {
        if (!buffer.isEmpty()) {
            flushBuffer("shutdown");
        }
    }

    @Transactional
    public synchronized void flushBuffer(String reason) {
        if (buffer.isEmpty()) {
            return;
        }

        Map<String, PendingSearch> snapshot = Map.copyOf(buffer);
        buffer.clear();

        Instant now = Instant.now();
        long writes = 0;

        for (Map.Entry<String, PendingSearch> entry : snapshot.entrySet()) {
            String normalized = entry.getKey();
            PendingSearch pending = entry.getValue();
            SearchQuery query = repository.findByQueryNormalized(normalized).orElse(null);

            if (query == null) {
                query = new SearchQuery();
                query.setQuery(pending.displayQuery());
                query.setQueryNormalized(normalized);
                query.setTotalCount(pending.count());
                query.setRecentScore(pending.count());
                query.setLastSearchedAt(now);
            } else {
                query.setTotalCount(query.getTotalCount() + pending.count());
                double decayed = applyDecay(query.getRecentScore(), query.getLastSearchedAt(), now);
                query.setRecentScore(decayed + pending.count());
                query.setLastSearchedAt(now);
            }

            repository.save(query);
            writes++;
            cacheService.invalidateAllPrefixesForQuery(normalized);
        }

        metricsService.recordDbWrite(writes);
        metricsService.recordFlushedBatch();
        trendingService.invalidateCache();

        log.info("Flushed batch reason={} uniqueQueries={} totalEvents={} dbWrites={}",
                reason, snapshot.size(), totalBufferedEvents.get(), writes);
    }

    public long getPendingBufferSize() {
        return buffer.size();
    }

    public long getTotalBufferedEvents() {
        return totalBufferedEvents.get();
    }

    private double applyDecay(double currentScore, Instant lastSearchedAt, Instant now) {
        if (lastSearchedAt == null || currentScore <= 0) {
            return 0;
        }
        double hoursElapsed = Duration.between(lastSearchedAt, now).toMillis() / 3_600_000.0;
        double decayFactor = Math.pow(0.5, hoursElapsed / decayHalfLifeHours);
        return currentScore * decayFactor;
    }

    private static class PendingSearch {
        private final String displayQuery;
        private long count;

        PendingSearch(String displayQuery, long count) {
            this.displayQuery = displayQuery;
            this.count = count;
        }

        void increment() {
            count++;
        }

        String displayQuery() {
            return displayQuery;
        }

        long count() {
            return count;
        }
    }
}
