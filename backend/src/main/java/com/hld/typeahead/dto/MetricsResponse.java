package com.hld.typeahead.dto;

public record MetricsResponse(
        long cacheHits,
        long cacheMisses,
        double cacheHitRate,
        long dbReads,
        long dbWrites,
        long bufferedSearches,
        long flushedBatches,
        long pendingBufferSize,
        double suggestP95LatencyMs
) {}
