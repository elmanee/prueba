const API_BASE = (sessionStorage.getItem('gpago-api') || window.__GPAGO_CONFIG__?.apiBaseUrl || 'http://localhost:8080').replace(/\/$/, '');

export async function api(path, { method = 'GET', body, token, headers = {} } = {}) {
  const response = await fetch(`${API_BASE}${path}`, {
    method,
    headers: {
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  });
  const raw = await response.text();
  let data = null;
  if (raw) {
    try { data = JSON.parse(raw); } catch { data = { message: raw }; }
  }
  if (!response.ok) {
    const error = new Error(data?.message || data?.error || `La solicitud respondió ${response.status}`);
    error.status = response.status;
    error.data = data;
    throw error;
  }
  return { status: response.status, data };
}

export const apiBase = () => API_BASE;
export const mxn = value => new Intl.NumberFormat('es-MX', { style: 'currency', currency: 'MXN' }).format(Number(value || 0));
