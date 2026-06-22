package com.hld.typeahead.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class MetricsService {

    private final AtomicLong dbReads = new AtomicLong();
    private final AtomicLong dbWrites = new AtomicLong();
    private final AtomicLong bufferedSearches = new AtomicLong();
    private final AtomicLong flushedBatches = new AtomicLong();
    private final List<Long> suggestLatencies = Collections.synchronizedList(new ArrayList<>());

    public void recordDbRead() {
        dbReads.incrementAndGet();
    }

    public void recordDbWrite(long count) {
        dbWrites.addAndGet(count);
    }

    public void recordBufferedSearch() {
        bufferedSearches.incrementAndGet();
    }

    public void recordFlushedBatch() {
        flushedBatches.incrementAndGet();
    }

    public void recordSuggestLatency(long latencyMs) {
        suggestLatencies.add(latencyMs);
        if (suggestLatencies.size() > 1000) {
            suggestLatencies.subList(0, suggestLatencies.size() - 1000).clear();
        }
    }

    public long getDbReads() {
        return dbReads.get();
    }

    public long getDbWrites() {
        return dbWrites.get();
    }

    public long getBufferedSearches() {
        return bufferedSearches.get();
    }

    public long getFlushedBatches() {
        return flushedBatches.get();
    }

    public double getSuggestP95LatencyMs() {
        if (suggestLatencies.isEmpty()) {
            return 0.0;
        }
        List<Long> copy = new ArrayList<>(suggestLatencies);
        Collections.sort(copy);
        int index = (int) Math.ceil(0.95 * copy.size()) - 1;
        index = Math.max(0, Math.min(index, copy.size() - 1));
        return copy.get(index);
    }
}
