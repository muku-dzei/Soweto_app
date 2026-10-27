import test from 'node:test';
import assert from 'node:assert/strict';
import { loadCoreConfig, loadGatewayConfig } from '../src/config.js';

test('core configuration rejects a missing or short internal secret', () => {
  assert.throws(() => loadCoreConfig({}), /INTERNAL_SECRET/);
  assert.throws(() => loadCoreConfig({ INTERNAL_SECRET: 'short' }), /at least 32/);
});

test('core configuration parses an explicit port', () => {
  assert.deepEqual(loadCoreConfig({ INTERNAL_SECRET: 'a'.repeat(32), CORE_PORT: '6101' }), {
    internalSecret: 'a'.repeat(32),
    port: 6101
  });
});

test('gateway configuration requires valid origins and seller token mappings', () => {
  const config = loadGatewayConfig({
    INTERNAL_SECRET: 'b'.repeat(32),
    GATEWAY_PORT: '6100',
    CORE_BASE_URL: 'http://127.0.0.1:6101',
    ALLOWED_ORIGINS: 'https://app.example.test,https://admin.example.test',
    SELLER_TOKENS_JSON: '{"token-123":{"sellerId":"seller-7"}}'
  });

  assert.equal(config.port, 6100);
  assert.equal(config.coreBaseUrl, 'http://127.0.0.1:6101');
  assert.deepEqual(config.allowedOrigins, ['https://app.example.test', 'https://admin.example.test']);
  assert.deepEqual(config.sellerTokens.get('token-123'), { sellerId: 'seller-7' });
});

test('gateway configuration rejects wildcard CORS and malformed seller mappings', () => {
  const base = {
    INTERNAL_SECRET: 'c'.repeat(32),
    CORE_BASE_URL: 'http://127.0.0.1:5001'
  };
  assert.throws(() => loadGatewayConfig({ ...base, ALLOWED_ORIGINS: '*' }), /wildcard/);
  assert.throws(() => loadGatewayConfig({ ...base, SELLER_TOKENS_JSON: '[]' }), /object/);
});
