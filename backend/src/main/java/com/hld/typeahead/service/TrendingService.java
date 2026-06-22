package com.hld.typeahead.service;

import com.hld.typeahead.cache.DistributedCacheService;
import com.hld.typeahead.dto.SuggestionDto;
import com.hld.typeahead.dto.TrendingResponse;
import com.hld.typeahead.model.SearchQuery;
import com.hld.typeahead.repository.SearchQueryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TrendingService {

    private final SearchQueryRepository repository;
    private final MetricsService metricsService;
    private final double popWeight;
    private final double recWeight;
    private final ConcurrentHashMap<String, CachedTrending> cache = new ConcurrentHashMap<>();
    private static final long TRENDING_TTL_MS = 30_000;

    public TrendingService(
            SearchQueryRepository repository,
            MetricsService metricsService,
            @Value("${app.ranking.popularity-weight:0.6}") double popWeight,
            @Value("${app.ranking.recency-weight:0.4}") double recWeight) {
        this.repository = repository;
        this.metricsService = metricsService;
        this.popWeight = popWeight;
        this.recWeight = recWeight;
    }

    public TrendingResponse getTrending(boolean recencyAware) {
        long start = System.currentTimeMillis();
        String mode = recencyAware ? "recency-aware" : "popularity";
        CachedTrending cached = cache.get(mode);
        if (cached != null && !cached.isExpired()) {
            return new TrendingResponse(cached.items(), mode, System.currentTimeMillis() - start);
        }

        metricsService.recordDbRead();
        List<SearchQuery> results = recencyAware
                ? repository.findTopTrending(PageRequest.of(0, 10))
                : repository.findTopPopular(PageRequest.of(0, 10));

        List<SuggestionDto> trending = results.stream()
                .map(q -> new SuggestionDto(
                        q.getQuery(),
                        q.getTotalCount(),
                        recencyAware
                                ? q.getTotalCount() * popWeight + q.getRecentScore() * recWeight
                                : q.getTotalCount()
                ))
                .toList();

        cache.put(mode, new CachedTrending(trending, System.currentTimeMillis() + TRENDING_TTL_MS));
        return new TrendingResponse(trending, mode, System.currentTimeMillis() - start);
    }

    public void invalidateCache() {
        cache.clear();
    }

    private record CachedTrending(List<SuggestionDto> items, long expiresAtMs) {
        boolean isExpired() {
            return System.currentTimeMillis() > expiresAtMs;
        }
    }
}
