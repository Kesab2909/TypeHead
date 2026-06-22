package com.hld.typeahead.service;

import com.hld.typeahead.model.SearchQuery;
import com.hld.typeahead.repository.SearchQueryRepository;
import com.opencsv.CSVReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.FileReader;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


@Component
@Order(1)
public class DataIngestionService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataIngestionService.class);

    private final SearchQueryRepository repository;
    private final TransactionTemplate transactionTemplate;
    private final QueryNormalizer normalizer;
    private final boolean enabled;
    private final String csvPath;
    private final int batchSize;
    private final long maxRows;

    public DataIngestionService(
            SearchQueryRepository repository,
            TransactionTemplate transactionTemplate,
            QueryNormalizer normalizer,
            @Value("${app.ingestion.enabled:true}") boolean enabled,
            @Value("${app.ingestion.csv-path:../data/amazon_products.csv}") String csvPath,
            @Value("${app.ingestion.batch-size:1000}") int batchSize,
            @Value("${app.ingestion.max-rows:0}") long maxRows) {
        this.repository = repository;
        this.transactionTemplate = transactionTemplate;
        this.normalizer = normalizer;
        this.enabled = enabled;
        this.csvPath = csvPath;
        this.batchSize = batchSize;
        this.maxRows = maxRows;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled) {
            log.info("Dataset ingestion disabled");
            return;
        }

        long existing = repository.count();
        if (existing >= 100_000) {
            log.info("Database already contains {} queries, skipping ingestion", existing);
            return;
        }

        Path path = Path.of(csvPath).toAbsolutePath().normalize();
        log.info("Starting ingestion from {}", path);

        long start = System.currentTimeMillis();
        long imported = 0;
        List<SearchQuery> batch = new ArrayList<>(batchSize);
        Set<String> seenQueries = new HashSet<>();

        try (CSVReader reader = new CSVReader(new FileReader(path.toFile()))) {
            reader.readNext(); // header
            String[] row;
            while ((row = reader.readNext()) != null) {
                if (row.length < 11) {
                    continue;
                }
                String title = row[1].trim();
if (title.isEmpty()) {
    continue;
}

String normalized = normalizer.normalize(title);

if (!seenQueries.add(normalized)) {
    continue;
}

                long reviews = parseLong(row[5]);
                long bought = parseLong(row[10]);
                long count = Math.max(1, reviews + bought);

                SearchQuery query = new SearchQuery();
                query.setQuery(title);
                query.setQueryNormalized(normalized);
                query.setTotalCount(count);
                query.setRecentScore(Math.log1p(count));
                query.setLastSearchedAt(Instant.now());
                batch.add(query);

                if (batch.size() >= batchSize) {
                    imported += persistBatch(batch);
                    batch.clear();
                    if (imported % 50_000 == 0) {
                        log.info("Ingested {} queries...", imported);
                    }
                }

                if (maxRows > 0 && imported >= maxRows) {
                    break;
                }
            }

            if (!batch.isEmpty()) {
                imported += persistBatch(batch);
            }
        }

        long elapsed = System.currentTimeMillis() - start;
        log.info("Ingestion complete: {} queries in {} ms", imported, elapsed);
    }

    private int persistBatch(List<SearchQuery> batch) {
        Integer saved = transactionTemplate.execute(status -> {
            repository.saveAll(batch);
            return batch.size();
        });
        return saved == null ? 0 : saved;
    }

    private long parseLong(String value) {
        try {
            if (value == null || value.isBlank()) {
                return 0;
            }
            return (long) Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
