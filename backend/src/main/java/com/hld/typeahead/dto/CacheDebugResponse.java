package com.hld.typeahead.dto;

public record CacheDebugResponse(
        String prefix,
        String cacheKey,
        String responsibleNode,
        boolean cacheHit,
        long cacheHits,
        long cacheMisses,
        double cacheHitRate
) {}
