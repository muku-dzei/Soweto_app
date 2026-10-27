import express from 'express';
import cors from 'cors';

async function responseBody(response) {
  try {
    return await response.json();
  } catch {
    return { error: { code: 'INVALID_CORE_RESPONSE', message: 'Marketplace service returned an invalid response' } };
  }
}

export function createGatewayApp({
  coreBaseUrl,
  internalSecret,
  allowedOrigins,
  sellerTokens,
  requestTimeoutMs,
  fetchImpl = fetch
}) {
  const app = express();
  app.disable('x-powered-by');
  app.use(cors({
    origin(origin, callback) {
      callback(null, !origin || allowedOrigins.includes(origin));
    }
  }));
  app.use(express.json({ limit: '32kb' }));

  const coreRequest = async (path, options = {}) => {
    const headers = { 'x-internal-secret': internalSecret, ...options.headers };
    return fetchImpl(`${coreBaseUrl}${path}`, {
      ...options,
      headers,
      signal: AbortSignal.timeout(requestTimeoutMs)
    });
  };

  const relay = async (response, coreResponse) => {
    response.status(coreResponse.status).json(await responseBody(coreResponse));
  };

  app.get('/health', (_request, response) => response.json({ status: 'healthy', service: 'marketplace-gateway' }));

  app.get('/api/v1/marketplace/items', async (request, response, next) => {
    try {
      const query = request.query.status ? `?status=${encodeURIComponent(request.query.status)}` : '';
      await relay(response, await coreRequest(`/api/internal/listings${query}`));
    } catch (error) { next(error); }
  });

  app.get('/api/v1/marketplace/items/:id', async (request, response, next) => {
    try {
      await relay(response, await coreRequest(`/api/internal/listings/${encodeURIComponent(request.params.id)}`));
    } catch (error) { next(error); }
  });

  app.post('/api/v1/marketplace/items', async (request, response, next) => {
    const authorization = request.get('authorization') ?? '';
    const token = authorization.startsWith('Bearer ') ? authorization.slice(7) : '';
    const identity = sellerTokens.get(token);
    if (!identity) {
      return response.status(401).json({ error: { code: 'AUTH_REQUIRED', message: 'A valid seller token is required' } });
    }
    try {
      const payload = { title: request.body.title, price: request.body.price, sellerId: identity.sellerId };
      await relay(response, await coreRequest('/api/internal/listings', {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify(payload)
      }));
    } catch (error) { next(error); }
  });

  app.use((error, _request, response, _next) => {
    if (error instanceof SyntaxError) {
      return response.status(400).json({ error: { code: 'INVALID_JSON', message: 'Request body must be valid JSON' } });
    }
    response.status(503).json({
      error: { code: 'CORE_UNAVAILABLE', message: 'Marketplace service is temporarily unavailable' }
    });
  });
  return app;
}
