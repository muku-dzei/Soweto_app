import crypto from 'node:crypto';
import express from 'express';

function secretsMatch(actual, expected) {
  if (typeof actual !== 'string') return false;
  const left = Buffer.from(actual);
  const right = Buffer.from(expected);
  return left.length === right.length && crypto.timingSafeEqual(left, right);
}

export function createCoreApp({ internalSecret, store }) {
  if (!internalSecret || !store) throw new Error('internalSecret and store are required');
  const app = express();
  app.disable('x-powered-by');
  app.use(express.json({ limit: '32kb' }));

  app.get('/health', (_request, response) => response.json({ status: 'healthy', service: 'marketplace-core' }));

  app.use('/api/internal', (request, response, next) => {
    if (!secretsMatch(request.get('x-internal-secret'), internalSecret)) {
      return response.status(403).json({ error: { code: 'INTERNAL_AUTH_FAILED', message: 'Access denied' } });
    }
    next();
  });

  app.get('/api/internal/listings', (request, response) => {
    const data = store.list(request.query.status);
    response.json({ count: data.length, data });
  });

  app.get('/api/internal/listings/:id', (request, response) => {
    const listing = store.find(request.params.id);
    if (!listing) return response.status(404).json({ error: { code: 'LISTING_NOT_FOUND', message: 'Listing not found' } });
    response.json({ data: listing });
  });

  app.post('/api/internal/listings', (request, response) => {
    try {
      response.status(201).json({ data: store.create(request.body) });
    } catch (error) {
      if (error.code === 'INVALID_LISTING') {
        return response.status(400).json({ error: { code: error.code, message: error.message } });
      }
      throw error;
    }
  });

  app.use((error, _request, response, _next) => {
    if (error instanceof SyntaxError) {
      return response.status(400).json({ error: { code: 'INVALID_JSON', message: 'Request body must be valid JSON' } });
    }
    response.status(500).json({ error: { code: 'INTERNAL_ERROR', message: 'Unexpected server error' } });
  });
  return app;
}
