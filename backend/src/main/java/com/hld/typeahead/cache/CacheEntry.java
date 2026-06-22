package com.hld.typeahead.cache;

import java.time.Instant;
import java.util.List;

public record CacheEntry(List<String> suggestions, Instant expiresAt) {

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }
}
