package com.hld.typeahead.cache;

import java.util.concurrent.ConcurrentHashMap;

public class CacheNode {

    private final String id;
    private final ConcurrentHashMap<String, CacheEntry> store = new ConcurrentHashMap<>();

    public CacheNode(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public CacheEntry get(String key) {
        CacheEntry entry = store.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.isExpired()) {
            store.remove(key, entry);
            return null;
        }
        return entry;
    }

    public void put(String key, CacheEntry entry) {
        store.put(key, entry);
    }

    public void invalidate(String key) {
        store.remove(key);
    }

    public int size() {
        return store.size();
    }
}
