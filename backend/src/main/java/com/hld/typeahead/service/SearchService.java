package com.hld.typeahead.service;

import com.hld.typeahead.dto.SearchResponse;
import org.springframework.stereotype.Service;

@Service
public class SearchService {

    private final BatchWriteService batchWriteService;
    private final QueryNormalizer normalizer;

    public SearchService(BatchWriteService batchWriteService, QueryNormalizer normalizer) {
        this.batchWriteService = batchWriteService;
        this.normalizer = normalizer;
    }

    public SearchResponse submitSearch(String rawQuery) {
        String normalized = normalizer.normalize(rawQuery);
        if (normalized.isEmpty()) {
            return new SearchResponse("Searched", rawQuery == null ? "" : rawQuery.trim(), false);
        }
        batchWriteService.bufferSearch(normalized, rawQuery.trim());
        return new SearchResponse("Searched", rawQuery.trim(), true);
    }
}
