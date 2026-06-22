package com.hld.typeahead.dto;

public record SuggestionDto(String query, long count, double score) {}
