package com.hld.typeahead.service;

import com.hld.typeahead.cache.DistributedCacheService;
import com.hld.typeahead.dto.SuggestionDto;
import com.hld.typeahead.dto.SuggestResponse;
import com.hld.typeahead.model.SearchQuery;
import com.hld.typeahead.repository.SearchQueryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class SuggestionService {

    private final SearchQueryRepository repository;
    private final DistributedCacheService cacheService;
    private final MetricsService metricsService;
    private final QueryNormalizer normalizer;
    private final double popWeight;
    private final double recWeight;

    public SuggestionService(
            SearchQueryRepository repository,
            DistributedCacheService cacheService,
            MetricsService metricsService,
            QueryNormalizer normalizer,
            @Value("${app.ranking.popularity-weight:0.6}") double popWeight,
            @Value("${app.ranking.recency-weight:0.4}") double recWeight) {
        this.repository = repository;
        this.cacheService = cacheService;
        this.metricsService = metricsService;
        this.normalizer = normalizer;
        this.popWeight = popWeight;
        this.recWeight = recWeight;
    }

    public SuggestResponse suggest(String rawPrefix, boolean recencyAware) {
        long start = System.currentTimeMillis();
        String prefix = normalizer.normalize(rawPrefix);

        if (prefix.isEmpty()) {
            long latency = System.currentTimeMillis() - start;
            metricsService.recordSuggestLatency(latency);
            return new SuggestResponse("", List.of(), recencyAware, latency, false, null);
        }

        String cacheKey = cacheService.buildKey(prefix, recencyAware);
        DistributedCacheService.CacheLookupResult lookup = cacheService.getSuggestions(cacheKey);

        if (lookup.hit() && lookup.cachedPayload() != null) {
            List<SuggestionDto> suggestions = cacheService.deserialize(lookup.cachedPayload());
            long latency = System.currentTimeMillis() - start;
            metricsService.recordSuggestLatency(latency);
            return new SuggestResponse(prefix, suggestions, recencyAware, latency, true, lookup.nodeId());
        }

        List<SuggestionDto> suggestions = loadFromDatabase(prefix, recencyAware);
        cacheService.putSuggestions(cacheKey, suggestions);

        long latency = System.currentTimeMillis() - start;
        metricsService.recordSuggestLatency(latency);
        return new SuggestResponse(prefix, suggestions, recencyAware, latency, false, lookup.nodeId());
    }

    private List<SuggestionDto> loadFromDatabase(String prefix, boolean recencyAware) {
        metricsService.recordDbRead();
        List<SearchQuery> results;
        PageRequest page = PageRequest.of(0, 100);  // Fetch more to sort in-memory

        results = repository.findByPrefixOrderByRecencyAwareScore(
        prefix,
        PageRequest.of(0, 10)
);

        if (results.isEmpty()) {
            return Collections.emptyList();
        }

        List<SuggestionDto> suggestions = results.stream()
                .map(q -> new SuggestionDto(
                        q.getQuery(),
                        q.getTotalCount(),
                        computeScore(q, recencyAware)
                ))
                .toList();

        // Sort in-memory by computed score
        if (recencyAware) {
            suggestions = suggestions.stream()
                    .sorted((a, b) -> Double.compare(b.score(), a.score()))
                    .limit(10)
                    .toList();
        } else {
            suggestions = suggestions.stream()
                    .limit(10)
                    .toList();
        }

        return suggestions;
    }

    private double computeScore(SearchQuery query, boolean recencyAware) {
        if (!recencyAware) {
            return query.getTotalCount();
        }
        return query.getTotalCount() * popWeight + query.getRecentScore() * recWeight;
    }
}
