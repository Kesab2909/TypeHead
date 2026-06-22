import { useCallback, useEffect, useRef, useState } from 'react';
import {
  fetchCacheDebug,
  fetchMetrics,
  fetchSuggestions,
  fetchTrending,
  submitSearch,
} from './api';

function useDebouncedValue(value, delayMs) {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delayMs);
    return () => clearTimeout(timer);
  }, [value, delayMs]);

  return debounced;
}

export default function App() {
  const [query, setQuery] = useState('');
  const [recencyAware, setRecencyAware] = useState(true);
  const [suggestions, setSuggestions] = useState([]);
  const [activeIndex, setActiveIndex] = useState(-1);
  const [suggestLoading, setSuggestLoading] = useState(false);
  const [suggestError, setSuggestError] = useState('');
  const [suggestMeta, setSuggestMeta] = useState(null);
  const [searchLoading, setSearchLoading] = useState(false);
  const [searchError, setSearchError] = useState('');
  const [searchResponse, setSearchResponse] = useState(null);
  const [trending, setTrending] = useState([]);
  const [trendingLoading, setTrendingLoading] = useState(true);
  const [trendingError, setTrendingError] = useState('');
  const [metrics, setMetrics] = useState(null);
  const [cacheDebug, setCacheDebug] = useState(null);

  const inputRef = useRef(null);
  const debouncedQuery = useDebouncedValue(query, 300);

  const loadTrending = useCallback(async () => {
    setTrendingLoading(true);
    setTrendingError('');
    try {
      const data = await fetchTrending(recencyAware);
      setTrending(data.trending || []);
    } catch (error) {
      setTrendingError(error.message);
    } finally {
      setTrendingLoading(false);
    }
  }, [recencyAware]);

  const loadMetrics = useCallback(async () => {
    try {
      const data = await fetchMetrics();
      setMetrics(data);
    } catch {
      // metrics panel is optional in UI
    }
  }, []);

  useEffect(() => {
    loadTrending();
  }, [loadTrending]);

  useEffect(() => {
    loadMetrics();
    const interval = setInterval(loadMetrics, 5000);
    return () => clearInterval(interval);
  }, [loadMetrics]);

  useEffect(() => {
    let cancelled = false;

    async function loadSuggestions() {
      if (!debouncedQuery.trim()) {
        setSuggestions([]);
        setSuggestMeta(null);
        setSuggestError('');
        setActiveIndex(-1);
        return;
      }

      setSuggestLoading(true);
      setSuggestError('');
      try {
        const data = await fetchSuggestions(debouncedQuery, recencyAware);
        if (cancelled) return;
        setSuggestions(data.suggestions || []);
        setSuggestMeta(data);
        setActiveIndex(-1);

        const debug = await fetchCacheDebug(debouncedQuery);
        if (!cancelled) {
          setCacheDebug(debug);
        }
      } catch (error) {
        if (!cancelled) {
          setSuggestError(error.message);
          setSuggestions([]);
        }
      } finally {
        if (!cancelled) {
          setSuggestLoading(false);
        }
      }
    }

    loadSuggestions();
    return () => {
      cancelled = true;
    };
  }, [debouncedQuery, recencyAware]);

  const performSearch = async (searchQuery) => {
    const trimmed = searchQuery.trim();
    if (!trimmed) return;

    setSearchLoading(true);
    setSearchError('');
    try {
      const response = await submitSearch(trimmed);
      setSearchResponse(response);
      await Promise.all([loadTrending(), loadMetrics()]);
    } catch (error) {
      setSearchError(error.message);
    } finally {
      setSearchLoading(false);
    }
  };

  const handleKeyDown = (event) => {
    if (!suggestions.length) {
      if (event.key === 'Enter') {
        event.preventDefault();
        performSearch(query);
      }
      return;
    }

    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setActiveIndex((prev) => (prev + 1) % suggestions.length);
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setActiveIndex((prev) => (prev <= 0 ? suggestions.length - 1 : prev - 1));
    } else if (event.key === 'Enter') {
      event.preventDefault();
      const selected = activeIndex >= 0 ? suggestions[activeIndex].query : query;
      setQuery(selected);
      performSearch(selected);
    } else if (event.key === 'Escape') {
      setSuggestions([]);
      setActiveIndex(-1);
    }
  };

  return (
    <div>
      <header className="app-header">
        <h1>Search Typeahead</h1>
        <p>Amazon product search with distributed cache, trending queries, and batch writes.</p>
      </header>

      <section className="search-panel">
        <div className="search-box">
          <div className="search-input-wrap">
            <input
              ref={inputRef}
              className="search-input"
              type="text"
              placeholder="Search products..."
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={handleKeyDown}
              aria-label="Search input"
              autoComplete="off"
            />
          </div>
          <button
            className="search-button"
            onClick={() => performSearch(query)}
            disabled={searchLoading || !query.trim()}
          >
            {searchLoading ? 'Searching...' : 'Search'}
          </button>
        </div>

        <div className="toggle-row">
          <span>Ranking mode:</span>
          <button
            className={`toggle-button secondary ${recencyAware ? 'active' : ''}`}
            onClick={() => setRecencyAware(true)}
          >
            Recency-aware
          </button>
          <button
            className={`toggle-button secondary ${!recencyAware ? 'active' : ''}`}
            onClick={() => setRecencyAware(false)}
          >
            Popularity only
          </button>
        </div>

        {suggestLoading && <div className="status loading">Loading suggestions...</div>}
        {suggestError && <div className="status error">{suggestError}</div>}

        {suggestions.length > 0 && (
          <ul className="suggestions" role="listbox">
            {suggestions.map((item, index) => (
              <li
                key={`${item.query}-${index}`}
                className={index === activeIndex ? 'active' : ''}
                role="option"
                aria-selected={index === activeIndex}
                onMouseEnter={() => setActiveIndex(index)}
                onClick={() => {
                  setQuery(item.query);
                  performSearch(item.query);
                }}
              >
                <span>{item.query}</span>
                <span className="suggestion-meta">
                  count: {item.count.toLocaleString()} | score: {item.score.toFixed(1)}
                </span>
              </li>
            ))}
          </ul>
        )}

        {suggestMeta && debouncedQuery.trim() && !suggestLoading && (
          <div className="status">
            {suggestMeta.cacheHit ? 'Cache hit' : 'Cache miss'} on {suggestMeta.cacheNode} ·{' '}
            {suggestMeta.latencyMs} ms
          </div>
        )}

        {searchResponse && (
          <div className="status success">
            API response: {JSON.stringify(searchResponse)}
          </div>
        )}
        {searchError && <div className="status error">{searchError}</div>}
      </section>

      <section className="trending-panel">
        <h2 className="section-title">Trending Searches</h2>
        {trendingLoading && <div className="status loading">Loading trending...</div>}
        {trendingError && <div className="status error">{trendingError}</div>}
        {!trendingLoading && !trendingError && (
          <div className="trending-list">
            {trending.map((item, index) => (
              <button
                key={`${item.query}-${index}`}
                className="trending-item"
                style={{ border: 'none', width: '100%', textAlign: 'left', cursor: 'pointer' }}
                onClick={() => {
                  setQuery(item.query);
                  performSearch(item.query);
                }}
              >
                <span>{index + 1}. {item.query}</span>
                <span className="suggestion-meta">score: {item.score.toFixed(1)}</span>
              </button>
            ))}
          </div>
        )}
      </section>

      {metrics && (
        <section className="metrics-panel">
          <h2 className="section-title">Performance Metrics</h2>
          <div className="metrics-grid">
            <div className="metric-card">
              <div className="metric-label">Cache hit rate</div>
              <div className="metric-value">{(metrics.cacheHitRate * 100).toFixed(1)}%</div>
            </div>
            <div className="metric-card">
              <div className="metric-label">Suggest p95 latency</div>
              <div className="metric-value">{metrics.suggestP95LatencyMs.toFixed(1)} ms</div>
            </div>
            <div className="metric-card">
              <div className="metric-label">DB reads</div>
              <div className="metric-value">{metrics.dbReads}</div>
            </div>
            <div className="metric-card">
              <div className="metric-label">DB writes (batched)</div>
              <div className="metric-value">{metrics.dbWrites}</div>
            </div>
            <div className="metric-card">
              <div className="metric-label">Buffered searches</div>
              <div className="metric-value">{metrics.bufferedSearches}</div>
            </div>
            <div className="metric-card">
              <div className="metric-label">Pending buffer</div>
              <div className="metric-value">{metrics.pendingBufferSize}</div>
            </div>
          </div>
        </section>
      )}

      {cacheDebug && debouncedQuery.trim() && (
        <section className="debug-panel">
          <h2 className="section-title">Cache Debug</h2>
          <pre className="debug-output">{JSON.stringify(cacheDebug, null, 2)}</pre>
        </section>
      )}
    </div>
  );
}
