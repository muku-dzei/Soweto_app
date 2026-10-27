import test from 'node:test';
import assert from 'node:assert/strict';
import { createCoreApp } from '../src/core-app.js';
import { createListingStore } from '../src/listing-store.js';

const secret = 'test-secret-that-is-at-least-32-chars';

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

async function json(response) {
  return { status: response.status, body: await response.json() };
}

test('health is public while listing routes require the internal secret', async () => {
  const app = createCoreApp({ internalSecret: secret, store: createListingStore() });
  await withServer(app, async base => {
    assert.equal((await json(await fetch(`${base}/health`))).status, 200);
    const denied = await json(await fetch(`${base}/api/internal/listings`));
    assert.equal(denied.status, 403);
    assert.equal(denied.body.error.code, 'INTERNAL_AUTH_FAILED');
  });
});

test('lists, filters and retrieves seeded listings', async () => {
  const store = createListingStore([
    { id: 'item-1', title: 'Fresh tomatoes', price: 25, status: 'active', sellerId: 'seller-1' },
    { id: 'item-2', title: 'Hidden eggs', price: 60, status: 'hidden', sellerId: 'seller-2' }
  ]);
  const app = createCoreApp({ internalSecret: secret, store });
  await withServer(app, async base => {
    const options = { headers: { 'x-internal-secret': secret } };
    const active = await json(await fetch(`${base}/api/internal/listings?status=active`, options));
    assert.equal(active.body.count, 1);
    assert.equal(active.body.data[0].id, 'item-1');
    const item = await json(await fetch(`${base}/api/internal/listings/item-2`, options));
    assert.equal(item.body.data.title, 'Hidden eggs');
  });
});

test('creates a normalized listing and rejects invalid title or price', async () => {
  const app = createCoreApp({ internalSecret: secret, store: createListingStore() });
  await withServer(app, async base => {
    const headers = { 'content-type': 'application/json', 'x-internal-secret': secret };
    const valid = await json(await fetch(`${base}/api/internal/listings`, {
      method: 'POST', headers, body: JSON.stringify({ title: '  Fresh tomatoes  ', price: 25, sellerId: 'seller-7' })
    }));
    assert.equal(valid.status, 201);
    assert.equal(valid.body.data.title, 'Fresh tomatoes');
    assert.equal(valid.body.data.sellerId, 'seller-7');

    for (const payload of [
      { title: ' ', price: 25, sellerId: 'seller-7' },
      { title: 'Eggs', price: 0, sellerId: 'seller-7' },
      { title: 'Eggs', price: 'not-a-number', sellerId: 'seller-7' },
      { title: 'Eggs', price: true, sellerId: 'seller-7' },
      { title: 'Eggs', price: [12], sellerId: 'seller-7' },
      { title: 'Eggs', price: 0.001, sellerId: 'seller-7' },
      { title: 'Eggs', price: 1e308, sellerId: 'seller-7' }
    ]) {
      const invalid = await json(await fetch(`${base}/api/internal/listings`, {
        method: 'POST', headers, body: JSON.stringify(payload)
      }));
      assert.equal(invalid.status, 400);
      assert.equal(invalid.body.error.code, 'INVALID_LISTING');
    }

    const remaining = await json(await fetch(`${base}/api/internal/listings`, { headers }));
    assert.equal(remaining.body.count, 1);
  });
});
