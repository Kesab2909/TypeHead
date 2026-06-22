package com.hld.typeahead.config;

import com.hld.typeahead.cache.CacheNode;
import com.hld.typeahead.cache.ConsistentHashRing;
import com.hld.typeahead.cache.DistributedCacheService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class CacheConfig {

    @Value("${app.cache.node-count:3}")
    private int nodeCount;

    @Value("${app.cache.virtual-nodes:150}")
    private int virtualNodes;

    @Value("${app.cache.ttl-seconds:120}")
    private long ttlSeconds;

    @Bean
    public ConsistentHashRing consistentHashRing() {
        List<CacheNode> nodes = new ArrayList<>();
        for (int i = 1; i <= nodeCount; i++) {
            nodes.add(new CacheNode("cache-node-" + i));
        }
        return new ConsistentHashRing(nodes, virtualNodes);
    }

    @Bean
    public DistributedCacheService distributedCacheService(ConsistentHashRing ring) {
        return new DistributedCacheService(ring, ttlSeconds);
    }
}
