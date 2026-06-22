package com.hld.typeahead.service;

import org.springframework.stereotype.Component;

@Component
public class QueryNormalizer {

    public String normalize(String query) {
        if (query == null) {
            return "";
        }
        return query.trim().toLowerCase().replaceAll("\\s+", " ");
    }
}
