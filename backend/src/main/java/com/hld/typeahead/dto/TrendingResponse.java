package com.hld.typeahead.dto;

import java.util.List;

public record TrendingResponse(
        List<SuggestionDto> trending,
        String rankingMode,
        long latencyMs
) {}
