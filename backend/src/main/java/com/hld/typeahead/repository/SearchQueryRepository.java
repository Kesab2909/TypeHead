package com.hld.typeahead.repository;

import com.hld.typeahead.model.SearchQuery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SearchQueryRepository extends JpaRepository<SearchQuery, Long> {

    Optional<SearchQuery> findByQueryNormalized(String queryNormalized);

    @Query("""
        SELECT sq FROM SearchQuery sq
        WHERE sq.queryNormalized LIKE CONCAT(:prefix, '%')
        ORDER BY sq.recentScore DESC, sq.totalCount DESC
        """)

    
    List<SearchQuery> findByPrefixOrderByRecencyAwareScore(
        @Param("prefix") String prefix,
        Pageable pageable);

    @Query("SELECT sq FROM SearchQuery sq ORDER BY sq.recentScore DESC")
    List<SearchQuery> findTopTrending(Pageable pageable);

    @Query("SELECT sq FROM SearchQuery sq ORDER BY sq.totalCount DESC")
    List<SearchQuery> findTopPopular(Pageable pageable);

    long count();

    @Modifying
    @Query("UPDATE SearchQuery sq SET sq.recentScore = sq.recentScore * :decayFactor WHERE sq.recentScore > 0.01")
    int applyGlobalDecay(@Param("decayFactor") double decayFactor);

    @Modifying
    @Query("UPDATE SearchQuery sq SET sq.recentScore = :score, sq.lastSearchedAt = :searchedAt, sq.updatedAt = :searchedAt WHERE sq.id = :id")
    void updateRecentScore(@Param("id") Long id, @Param("score") double score, @Param("searchedAt") Instant searchedAt);
}
