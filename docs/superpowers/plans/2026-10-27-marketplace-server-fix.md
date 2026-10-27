# Marketplace Server Branch Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the disconnected Node prototype into a testable, versioned marketplace gateway/core service without insecure default secrets or caller-controlled seller identities.

**Architecture:** Keep the two-process gateway/core experiment, but move it out of `.idea` into `marketplace-server/`. Export Express application factories for tests. The gateway owns public API authentication and derives seller identity from configured bearer tokens; the core requires a separately configured internal secret and owns listing validation/storage.

**Tech Stack:** Node.js 24, Express 4, built-in `fetch`, built-in `node:test`.

**Spec:** User request to fix `feature/add-marketplace-servers`; findings recorded in the conversation review.

## Global Constraints

- Routes use `/api/v1/marketplace/items` publicly and `/api/internal/listings` internally.
- No default secrets or credentials.
- Public reads remain unauthenticated; listing creation requires a configured seller token.
- Seller identity comes from the authenticated token, never the request body.
- Storage remains explicitly documented as an in-memory development adapter.
- Do not modify the Android application.

## Review Focus

- Missing or malformed configuration must fail startup clearly.
- Unknown bearer tokens must return 401 and never reach the core.
- A client-supplied `sellerId` must never override authenticated identity.
- Invalid title or price must return 400 without creating a listing.
- Core timeout/unavailability must return a stable 503 JSON error.

---

### Task 1: Package structure and secure configuration

**Files:**
- Delete: `.idea/connector.js`, `.idea/marketplace-core.js`, `.idea/package.json`
- Create: `marketplace-server/package.json`
- Create: `marketplace-server/src/config.js`
- Test: `marketplace-server/test/config.test.js`

**Interfaces:**
- Produces: `loadCoreConfig(env)` and `loadGatewayConfig(env)`.

- [ ] Write tests that reject absent/short internal secrets and parse explicit ports, origins and seller-token JSON.
- [ ] Run tests and verify they fail because the module does not exist.
- [ ] Implement the minimal configuration loaders.
- [ ] Run tests and verify they pass.

### Task 2: Core listing service

**Files:**
- Create: `marketplace-server/src/listing-store.js`
- Create: `marketplace-server/src/core-app.js`
- Create: `marketplace-server/src/core-server.js`
- Test: `marketplace-server/test/core-app.test.js`

**Interfaces:**
- Consumes: `loadCoreConfig(env)`.
- Produces: `createListingStore(seed)` and `createCoreApp({ internalSecret, store })`.

- [ ] Write tests for internal authorization, public health, filtering, lookup, valid creation and invalid title/price.
- [ ] Run tests and verify they fail because the app does not exist.
- [ ] Implement the store and core app with normalized listings and stable JSON errors.
- [ ] Run tests and verify they pass.

### Task 3: Authenticated public gateway and documentation

**Files:**
- Create: `marketplace-server/src/gateway-app.js`
- Create: `marketplace-server/src/gateway-server.js`
- Create: `marketplace-server/README.md`
- Create: `marketplace-server/.env.example`
- Create: `marketplace-server/.gitignore`
- Test: `marketplace-server/test/gateway-app.test.js`

**Interfaces:**
- Consumes: `loadGatewayConfig(env)` and the core HTTP contract.
- Produces: `createGatewayApp({ coreBaseUrl, internalSecret, allowedOrigins, sellerTokens, requestTimeoutMs, fetchImpl })`.

- [ ] Write tests for public reads, token-required writes, seller spoofing prevention, allowlisted CORS and stable 503 errors.
- [ ] Run tests and verify they fail because the gateway does not exist.
- [ ] Implement the gateway with bearer-token mapping, sanitized payloads, fetch timeout and versioned routes.
- [ ] Document startup, environment variables, limitations and API calls.
- [ ] Run the entire test suite and verify all tests pass.
