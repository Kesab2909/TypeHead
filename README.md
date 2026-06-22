# Search Typeahead System

A full-stack search typeahead application built for the HLD assignment. It loads Amazon product titles as searchable queries, serves prefix suggestions through a distributed in-memory cache (consistent hashing), updates counts via batch writes, and ranks results using popularity plus recency-aware scoring.

## Tech Stack

| Layer | Technology |
|-------|------------|
| Backend | Spring Boot 3.2, Java 17, Maven |
| Frontend | React 18, Vite |
| Database | PostgreSQL 16 |
| Cache | In-memory distributed nodes + consistent hashing |
| Dataset | `data/amazon_products.csv` (~1.4M rows) |

## Architecture

```mermaid
flowchart LR
    UI[React UI] -->|GET /suggest| API[Spring Boot API]
    UI -->|POST /search| API
    API --> Cache[Distributed Cache]
    Cache -->|miss| DB[(PostgreSQL)]
    API --> Buffer[Batch Write Buffer]
    Buffer -->|flush| DB
    Buffer -->|invalidate| Cache
```

### Design Highlights

1. **Query storage** — `search_queries` table stores display query, normalized query, total count, and decaying `recent_score`.
2. **Prefix lookup** — `LIKE prefix%` with JPA + indexes on `query_normalized`.
3. **Distributed cache** — 3 logical cache nodes; SHA-256 consistent hashing with virtual nodes routes prefix keys.
4. **Cache behavior** — TTL (120s), prefix invalidation on batch flush, separate keys for popularity vs recency-aware ranking.
5. **Batch writes** — searches buffered in memory, aggregated by normalized query, flushed every 5s or 500 unique queries.
6. **Recency ranking** — `score = 0.6 * totalCount + 0.4 * recentScore`; recent score decays with 24h half-life so spikes fade.
7. **Trending** — top 10 by recent score (or total count in basic mode), cached for 30s.

## Dataset

Source file: `data/amazon_products.csv`

| Column | Usage |
|--------|-------|
| `title` | Search query text |
| `reviews` | Popularity input |
| `boughtInLastMonth` | Popularity + recency seed |

Derived count: `max(1, reviews + boughtInLastMonth)`

## Prerequisites

- Java 17+ (Java 21 works)
- Maven 3.9+ **or** use included Maven Wrapper
- Node.js 18+
- Docker Desktop (for PostgreSQL)

## Quick Start

### 1. Start PostgreSQL

```bash
docker compose up -d
```

### 2. Start Backend

```bash
cd backend
./mvnw spring-boot:run
```

On Windows:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

First startup ingests the CSV if the database has fewer than 100,000 queries. Full import of ~1.4M rows can take 20–40 minutes depending on hardware.

To limit ingestion during development, set in `application.yml`:

```yaml
app:
  ingestion:
    max-rows: 150000
```

### 3. Start Frontend

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173

## API Documentation

### GET `/suggest?q=<prefix>&recencyAware=true`

Returns up to 10 prefix matches sorted by ranking mode.

Example response:

```json
{
  "prefix": "iphone",
  "suggestions": [
    { "query": "iphone case", "count": 1200, "score": 840.5 }
  ],
  "recencyAware": true,
  "latencyMs": 4,
  "cacheHit": true,
  "cacheNode": "cache-node-2"
}
```

### POST `/search`

Request:

```json
{ "query": "luggage set" }
```

Response:

```json
{ "message": "Searched", "query": "luggage set", "buffered": true }
```

### GET `/cache/debug?prefix=<prefix>`

Shows responsible cache node and hit/miss stats.

### GET `/trending?recencyAware=true`

Returns top 10 trending queries.

### GET `/metrics`

Returns cache hit rate, p95 suggest latency, DB read/write counts, and batch buffer stats.

## Performance Notes

- Suggestion path checks distributed cache first; DB read only on miss.
- Repeated searches aggregate in memory before DB flush (write reduction).
- Toggle **Recency-aware** vs **Popularity only** in UI to compare ranking modes.
- Metrics panel refreshes every 5 seconds.

## Failure Trade-offs (Batch Writes)

If the app crashes before a flush:

- Buffered searches since last flush are lost.
- Suggestions/trending may be stale until TTL expiry or next flush.
- Trade-off: much lower DB write pressure vs eventual consistency.

## Project Structure

```
HLD Project/
├── backend/          Spring Boot API
├── frontend/         React UI
├── data/             Amazon CSV dataset
├── docker-compose.yml
└── README.md
```

## Screenshots

Run the app locally and capture:

1. Typeahead suggestions while typing
2. Trending searches panel
3. Cache debug JSON for a prefix
4. Metrics panel after several searches

## License

Assignment project for educational use.
