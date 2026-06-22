package com.hld.typeahead.controller;

import com.hld.typeahead.dto.SearchRequest;
import com.hld.typeahead.dto.SearchResponse;
import com.hld.typeahead.dto.SuggestResponse;
import com.hld.typeahead.service.SearchService;
import com.hld.typeahead.service.SuggestionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SearchController {

    private final SuggestionService suggestionService;
    private final SearchService searchService;

    public SearchController(SuggestionService suggestionService, SearchService searchService) {
        this.suggestionService = suggestionService;
        this.searchService = searchService;
    }

    @GetMapping("/suggest")
    public SuggestResponse suggest(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "true") boolean recencyAware) {
        return suggestionService.suggest(q == null ? "" : q, recencyAware);
    }

    @PostMapping("/search")
    public SearchResponse search(@Valid @RequestBody SearchRequest request) {
        return searchService.submitSearch(request.query());
    }
}
