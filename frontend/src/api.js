const API_BASE = '';

export async function fetchSuggestions(prefix, recencyAware = true) {
  const params = new URLSearchParams({ q: prefix, recencyAware: String(recencyAware) });
  const response = await fetch(`${API_BASE}/suggest?${params}`);
  if (!response.ok) {
    throw new Error('Failed to fetch suggestions');
  }
  return response.json();
}

export async function submitSearch(query) {
  const response = await fetch(`${API_BASE}/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query }),
  });
  if (!response.ok) {
    throw new Error('Search submission failed');
  }
  return response.json();
}

export async function fetchTrending(recencyAware = true) {
  const params = new URLSearchParams({ recencyAware: String(recencyAware) });
  const response = await fetch(`${API_BASE}/trending?${params}`);
  if (!response.ok) {
    throw new Error('Failed to fetch trending searches');
  }
  return response.json();
}

export async function fetchMetrics() {
  const response = await fetch(`${API_BASE}/metrics`);
  if (!response.ok) {
    throw new Error('Failed to fetch metrics');
  }
  return response.json();
}

export async function fetchCacheDebug(prefix) {
  const params = new URLSearchParams({ prefix });
  const response = await fetch(`${API_BASE}/cache/debug?${params}`);
  if (!response.ok) {
    throw new Error('Failed to fetch cache debug info');
  }
  return response.json();
}
