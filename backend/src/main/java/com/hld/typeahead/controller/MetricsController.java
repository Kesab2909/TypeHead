package com.hld.typeahead.controller;

import com.hld.typeahead.dto.MetricsResponse;
import com.hld.typeahead.dto.TrendingResponse;
import com.hld.typeahead.cache.DistributedCacheService;
import com.hld.typeahead.service.BatchWriteService;
import com.hld.typeahead.service.MetricsService;
import com.hld.typeahead.service.TrendingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MetricsController {

    private final MetricsService metricsService;
    private final DistributedCacheService cacheService;
    private final BatchWriteService batchWriteService;
    private final TrendingService trendingService;

    public MetricsController(
            MetricsService metricsService,
            DistributedCacheService cacheService,
            BatchWriteService batchWriteService,
            TrendingService trendingService) {
        this.metricsService = metricsService;
        this.cacheService = cacheService;
        this.batchWriteService = batchWriteService;
        this.trendingService = trendingService;
    }

    @GetMapping("/trending")
    public TrendingResponse trending(@RequestParam(defaultValue = "true") boolean recencyAware) {
        return trendingService.getTrending(recencyAware);
    }

    @GetMapping("/metrics")
    public MetricsResponse metrics() {
        return new MetricsResponse(
                cacheService.getHits(),
                cacheService.getMisses(),
                cacheService.getHitRate(),
                metricsService.getDbReads(),
                metricsService.getDbWrites(),
                metricsService.getBufferedSearches(),
                metricsService.getFlushedBatches(),
                batchWriteService.getPendingBufferSize(),
                metricsService.getSuggestP95LatencyMs()
        );
    }
}
