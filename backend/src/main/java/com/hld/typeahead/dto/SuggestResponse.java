package com.hld.typeahead.dto;

import java.util.List;

public record SuggestResponse(
        String prefix,
        List<SuggestionDto> suggestions,
        boolean recencyAware,
        long latencyMs,
        boolean cacheHit,
        String cacheNode
) {}
