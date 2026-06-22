package com.hld.typeahead.cache;

import com.hld.typeahead.dto.SuggestionDto;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class DistributedCacheService {

    private final ConsistentHashRing ring;
    private final long ttlSeconds;
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();

    public DistributedCacheService(ConsistentHashRing ring, long ttlSeconds) {
        this.ring = ring;
        this.ttlSeconds = ttlSeconds;
    }

    public CacheLookupResult getSuggestions(String cacheKey) {
        CacheNode node = ring.getNode(cacheKey);
        CacheEntry entry = node.get(cacheKey);
        if (entry != null) {
            hits.incrementAndGet();
            return new CacheLookupResult(node.getId(), true, entry.suggestions());
        }
        misses.incrementAndGet();
        return new CacheLookupResult(node.getId(), false, null);
    }

    public void putSuggestions(String cacheKey, List<SuggestionDto> suggestions) {
        CacheNode node = ring.getNode(cacheKey);
        List<String> serialized = suggestions.stream()
                .map(s -> s.query() + "||" + s.count() + "||" + s.score())
                .toList();
        Instant expiresAt = Instant.now().plusSeconds(ttlSeconds);
        node.put(cacheKey, new CacheEntry(serialized, expiresAt));
    }

    public List<SuggestionDto> deserialize(List<String> serialized) {
        return serialized.stream()
                .map(line -> {
                    String[] parts = line.split("\\|\\|", 3);
                    return new SuggestionDto(
                            parts[0],
                            Long.parseLong(parts[1]),
                            Double.parseDouble(parts[2])
                    );
                })
                .toList();
    }

    public void invalidatePrefix(String prefix) {
        CacheNode node = ring.getNode(buildKey(prefix, false));
        node.invalidate(buildKey(prefix, false));
        node.invalidate(buildKey(prefix, true));
    }

    public void invalidateAllPrefixesForQuery(String normalizedQuery) {
        for (int i = 1; i <= normalizedQuery.length(); i++) {
            invalidatePrefix(normalizedQuery.substring(0, i));
        }
    }

    public String buildKey(String prefix, boolean recencyAware) {
        return (recencyAware ? "ra:" : "pop:") + prefix.toLowerCase().trim();
    }

    public CacheNode resolveNode(String prefix) {
        return ring.getNode(buildKey(prefix, false));
    }

    public long getHits() {
        return hits.get();
    }

    public long getMisses() {
        return misses.get();
    }

    public double getHitRate() {
        long total = hits.get() + misses.get();
        return total == 0 ? 0.0 : (double) hits.get() / total;
    }

    public record CacheLookupResult(String nodeId, boolean hit, List<String> cachedPayload) {}
}
