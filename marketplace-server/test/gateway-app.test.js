import test from 'node:test';
import assert from 'node:assert/strict';
import { createGatewayApp } from '../src/gateway-app.js';

async function withServer(app, callback) {
  const server = app.listen(0, '127.0.0.1');
  await new Promise(resolve => server.once('listening', resolve));
  const { port } = server.address();
  try {
    return await callback(`http://127.0.0.1:${port}`);
  } finally {
    await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
  }
}

function appWith(fetchImpl, overrides = {}) {
  return createGatewayApp({
    coreBaseUrl: 'http://core.test',
    internalSecret: 'internal-secret-that-is-32-characters',
    allowedOrigins: ['https://allowed.example'],
    sellerTokens: new Map([['seller-token', { sellerId: 'seller-7' }]]),
    requestTimeoutMs: 100,
    fetchImpl,
    ...overrides
  });
}

test('public reads use the versioned route and forward the internal secret', async () => {
  let captured;
  const app = appWith(async (url, options) => {
    captured = { url, options };
    return new Response(JSON.stringify({ count: 0, data: [] }), { status: 200, headers: { 'content-type': 'application/json' } });
  });
  await withServer(app, async base => {
    const response = await fetch(`${base}/api/v1/marketplace/items?status=active`);
    assert.equal(response.status, 200);
    assert.equal(captured.url, 'http://core.test/api/internal/listings?status=active');
    assert.equal(captured.options.headers['x-internal-secret'], 'internal-secret-that-is-32-characters');
  });
});

test('listing creation requires a bearer token and derives seller identity from it', async () => {
  let forwarded;
  const app = appWith(async (_url, options) => {
    forwarded = JSON.parse(options.body);
    return new Response(JSON.stringify({ data: { id: 'item-1', ...forwarded } }), { status: 201, headers: { 'content-type': 'application/json' } });
  });
  await withServer(app, async base => {
    const denied = await fetch(`${base}/api/v1/marketplace/items`, {
      method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ title: 'Tomatoes', price: 25 })
    });
    assert.equal(denied.status, 401);

    const accepted = await fetch(`${base}/api/v1/marketplace/items`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', authorization: 'Bearer seller-token' },
      body: JSON.stringify({ title: 'Tomatoes', price: 25, sellerId: 'attacker' })
    });
    assert.equal(accepted.status, 201);
    assert.deepEqual(forwarded, { title: 'Tomatoes', price: 25, sellerId: 'seller-7' });
  });
});

test('CORS only echoes an allowlisted origin', async () => {
  const app = appWith(async () => new Response('{}', { status: 200, headers: { 'content-type': 'application/json' } }));
  await withServer(app, async base => {
    const allowed = await fetch(`${base}/api/v1/marketplace/items`, { headers: { origin: 'https://allowed.example' } });
    assert.equal(allowed.headers.get('access-control-allow-origin'), 'https://allowed.example');
    const denied = await fetch(`${base}/api/v1/marketplace/items`, { headers: { origin: 'https://other.example' } });
    assert.equal(denied.headers.get('access-control-allow-origin'), null);
  });
});

test('core unavailability returns a stable 503 error', async () => {
  const app = appWith(async () => { throw new TypeError('fetch failed'); });
  await withServer(app, async base => {
    const response = await fetch(`${base}/api/v1/marketplace/items`);
    assert.equal(response.status, 503);
    assert.deepEqual(await response.json(), {
      error: { code: 'CORE_UNAVAILABLE', message: 'Marketplace service is temporarily unavailable' }
    });
  });
});

test('a timeout while reading the core response body returns 503, not the upstream success status', async () => {
  const app = appWith(async () => ({
    status: 200,
    async json() {
      throw new DOMException('The operation was aborted', 'AbortError');
    }
  }));
  await withServer(app, async base => {
    const response = await fetch(`${base}/api/v1/marketplace/items`);
    assert.equal(response.status, 503);
    assert.equal((await response.json()).error.code, 'CORE_UNAVAILABLE');
  });
});

test('malformed core JSON returns a 502 response', async () => {
  const app = appWith(async () => new Response('not-json', { status: 200 }));
  await withServer(app, async base => {
    const response = await fetch(`${base}/api/v1/marketplace/items`);
    assert.equal(response.status, 502);
    assert.equal((await response.json()).error.code, 'INVALID_CORE_RESPONSE');
  });
});
