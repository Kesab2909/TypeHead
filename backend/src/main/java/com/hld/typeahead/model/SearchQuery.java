package com.hld.typeahead.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "search_queries", indexes = {
        @Index(name = "idx_query_normalized", columnList = "queryNormalized"),
        @Index(name = "idx_total_count", columnList = "totalCount"),
        @Index(name = "idx_recent_score", columnList = "recentScore")
})
public class SearchQuery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 512)
    private String query;

    @Column(nullable = false, length = 512)
    private String queryNormalized;

    @Column(nullable = false)
    private long totalCount;

    @Column(nullable = false)
    private double recentScore;

    private Instant lastSearchedAt;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
        if (lastSearchedAt == null) {
            lastSearchedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getQueryNormalized() {
        return queryNormalized;
    }

    public void setQueryNormalized(String queryNormalized) {
        this.queryNormalized = queryNormalized;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(long totalCount) {
        this.totalCount = totalCount;
    }

    public double getRecentScore() {
        return recentScore;
    }

    public void setRecentScore(double recentScore) {
        this.recentScore = recentScore;
    }

    public Instant getLastSearchedAt() {
        return lastSearchedAt;
    }

    public void setLastSearchedAt(Instant lastSearchedAt) {
        this.lastSearchedAt = lastSearchedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
