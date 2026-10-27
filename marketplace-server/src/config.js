function requiredSecret(env) {
  const value = env.INTERNAL_SECRET;
  if (!value) throw new Error('INTERNAL_SECRET is required');
  if (value.length < 32) throw new Error('INTERNAL_SECRET must be at least 32 characters');
  return value;
}

function port(value, fallback, name) {
  const parsed = Number(value ?? fallback);
  if (!Number.isInteger(parsed) || parsed < 1 || parsed > 65535) {
    throw new Error(`${name} must be an integer between 1 and 65535`);
  }
  return parsed;
}

function origins(value = '') {
  const result = value.split(',').map(item => item.trim()).filter(Boolean);
  if (result.includes('*')) throw new Error('ALLOWED_ORIGINS cannot contain a wildcard');
  for (const origin of result) {
    const parsed = new URL(origin);
    if (!['http:', 'https:'].includes(parsed.protocol) || parsed.origin !== origin) {
      throw new Error(`Invalid allowed origin: ${origin}`);
    }
  }
  return result;
}

function tokenMap(value = '{}') {
  let parsed;
  try {
    parsed = JSON.parse(value);
  } catch {
    throw new Error('SELLER_TOKENS_JSON must be valid JSON');
  }
  if (!parsed || Array.isArray(parsed) || typeof parsed !== 'object') {
    throw new Error('SELLER_TOKENS_JSON must be an object');
  }
  const result = new Map();
  for (const [token, identity] of Object.entries(parsed)) {
    if (!token || !identity || typeof identity.sellerId !== 'string' || !identity.sellerId.trim()) {
      throw new Error('Each seller token must map to a non-empty sellerId');
    }
    result.set(token, { sellerId: identity.sellerId.trim() });
  }
  return result;
}

export function loadCoreConfig(env = process.env) {
  return {
    internalSecret: requiredSecret(env),
    port: port(env.CORE_PORT, 5001, 'CORE_PORT')
  };
}

export function loadGatewayConfig(env = process.env) {
  const coreBaseUrl = env.CORE_BASE_URL ?? 'http://127.0.0.1:5001';
  const parsedUrl = new URL(coreBaseUrl);
  if (!['http:', 'https:'].includes(parsedUrl.protocol)) throw new Error('CORE_BASE_URL must use HTTP or HTTPS');
  return {
    internalSecret: requiredSecret(env),
    port: port(env.GATEWAY_PORT, 5000, 'GATEWAY_PORT'),
    coreBaseUrl: parsedUrl.toString().replace(/\/$/, ''),
    allowedOrigins: origins(env.ALLOWED_ORIGINS),
    sellerTokens: tokenMap(env.SELLER_TOKENS_JSON),
    requestTimeoutMs: port(env.REQUEST_TIMEOUT_MS, 5000, 'REQUEST_TIMEOUT_MS')
  };
}
