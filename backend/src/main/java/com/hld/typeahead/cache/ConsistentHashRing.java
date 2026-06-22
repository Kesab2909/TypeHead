package com.hld.typeahead.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ConsistentHashRing {

    private final TreeMap<Long, CacheNode> ring = new TreeMap<>();

    public ConsistentHashRing(List<CacheNode> nodes, int virtualNodesPerNode) {
        for (CacheNode node : nodes) {
            for (int i = 0; i < virtualNodesPerNode; i++) {
                String virtualKey = node.getId() + "#vn-" + i;
                ring.put(hash(virtualKey), node);
            }
        }
    }

    public CacheNode getNode(String key) {
        if (ring.isEmpty()) {
            throw new IllegalStateException("Consistent hash ring has no nodes");
        }
        long keyHash = hash(key);
        Map.Entry<Long, CacheNode> entry = ring.ceilingEntry(keyHash);
        if (entry == null) {
            entry = ring.firstEntry();
        }
        return entry.getValue();
    }

    public long hash(String key) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(key.getBytes(StandardCharsets.UTF_8));
            long hash = 0;
            for (int i = 0; i < 8; i++) {
                hash = (hash << 8) | (hashBytes[i] & 0xFF);
            }
            return hash;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
