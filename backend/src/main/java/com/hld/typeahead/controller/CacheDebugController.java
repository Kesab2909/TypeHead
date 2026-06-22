package com.hld.typeahead.controller;

import com.hld.typeahead.cache.DistributedCacheService;
import com.hld.typeahead.dto.CacheDebugResponse;
import com.hld.typeahead.service.QueryNormalizer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CacheDebugController {

    private final DistributedCacheService cacheService;
    private final QueryNormalizer normalizer;

    public CacheDebugController(DistributedCacheService cacheService, QueryNormalizer normalizer) {
        this.cacheService = cacheService;
        this.normalizer = normalizer;
    }

    @GetMapping("/cache/debug")
    public CacheDebugResponse debug(@RequestParam(required = false) String prefix) {
        String normalized = normalizer.normalize(prefix == null ? "" : prefix);
        String cacheKey = cacheService.buildKey(normalized, false);
        DistributedCacheService.CacheLookupResult lookup = cacheService.getSuggestions(cacheKey);

        return new CacheDebugResponse(
                normalized,
                cacheKey,
                lookup.nodeId(),
                lookup.hit(),
                cacheService.getHits(),
                cacheService.getMisses(),
                cacheService.getHitRate()
        );
    }
}
