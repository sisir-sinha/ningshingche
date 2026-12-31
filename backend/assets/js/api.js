(function (NC) {
  'use strict';

  const { supabase } = NC_CONFIG;
  const restBase = `${supabase.url.replace(/\/$/, '')}${supabase.restPath}`;

  class ApiError extends Error {
    constructor(message, options = {}) {
      super(message);
      this.name = 'ApiError';
      this.status = options.status || 0;
      this.code = options.code || '';
      this.details = options.details || '';
      this.hint = options.hint || '';
      this.body = options.body;
      this.isRpcMissing = this.code === 'PGRST202' || (
        this.status === 404 && /function.+schema cache|could not find the function/i.test(`${message} ${this.details}`)
      );
    }
  }

  function authHeaders() {
    const accessToken = NC.auth?.getAccessToken?.();
    const dashboardToken = NC.auth?.getDashboardToken?.();
    const dashboardSession = NC.auth?.getSessionToken?.();
    return {
      apikey: supabase.publishableKey,
      Authorization: `Bearer ${accessToken || supabase.publishableKey}`,
      ...(dashboardSession ? { 'x-dashboard-session': dashboardSession } : {}),
      ...(dashboardToken ? { 'x-dashboard-token': dashboardToken } : {}),
    };
  }

  function parseResponseBody(response, text) {
    if (!text) return null;
    const contentType = response.headers.get('content-type') || '';
    if (contentType.includes('json')) {
      try { return JSON.parse(text); } catch (_) { return text; }
    }
    return text;
  }

  async function request(url, options = {}) {
    const controller = new AbortController();
    const abortFromCaller = () => controller.abort();
    if (options.signal?.aborted) throw new DOMException('Request cancelled.', 'AbortError');
    options.signal?.addEventListener('abort', abortFromCaller, { once: true });
    const timeout = window.setTimeout(() => controller.abort(), options.timeout || NC_CONFIG.app.requestTimeoutMs);
    const headers = {
      Accept: 'application/json',
      ...authHeaders(),
      ...(options.body && !(options.body instanceof FormData) && !(options.body instanceof Blob)
        ? { 'Content-Type': 'application/json' } : {}),
      ...(options.headers || {}),
    };
    try {
      const response = await fetch(url, {
        method: options.method || 'GET', headers, body: options.body,
        signal: controller.signal, cache: options.cache || 'no-store',
      });
      const text = options.method === 'HEAD' ? '' : await response.text();
      const body = parseResponseBody(response, text);
      if (!response.ok) {
        const source = body && typeof body === 'object' ? body : {};
        throw new ApiError(source.message || source.error_description || `Request failed with status ${response.status}.`, {
          status: response.status, code: source.code, details: source.details || (typeof body === 'string' ? body : ''),
          hint: source.hint, body,
        });
      }
      return { data: body, response };
    } catch (error) {
      if (error.name === 'AbortError') {
        if (options.signal?.aborted) throw error;
        throw new ApiError('The request timed out. Please check your connection and try again.', { code: 'TIMEOUT' });
      }
      if (error instanceof ApiError) throw error;
      throw new ApiError('Unable to reach Supabase. Check your internet connection and configuration.', {
        code: 'NETWORK_ERROR', details: error.message,
      });
    } finally {
      window.clearTimeout(timeout);
      options.signal?.removeEventListener('abort', abortFromCaller);
    }
  }

  function cleanPayload(payload) {
    return Object.fromEntries(Object.entries(payload || {}).filter(([, value]) => value !== undefined));
  }

  async function rpc(functionName, payload = {}, options = {}) {
    const { data } = await request(`${restBase}/rpc/${functionName}`, {
      method: 'POST', headers: { Prefer: 'return=representation' },
      body: JSON.stringify(cleanPayload(payload)), signal: options.signal,
    });
    return data;
  }

  NC.api = Object.freeze({ request, rpc });
})(window.NC);
