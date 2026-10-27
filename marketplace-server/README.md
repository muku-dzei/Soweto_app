# Soweto marketplace server prototype

This directory contains the repaired version of the marketplace gateway experiment. It is separate from the Android application and does not replace the project's Java/MySQL server plan.

## What changed

- Backend files live in `marketplace-server/`, not IntelliJ's `.idea/` metadata directory.
- Public routes are versioned under `/api/v1`.
- All secrets and seller tokens must be provided through environment variables; there are no credential defaults.
- Listing creation requires a bearer token, and the server derives `sellerId` from that token.
- CORS only returns access headers for configured origins.
- The service validates listing titles and positive prices and returns stable JSON errors.
- Automated tests cover authorization, seller spoofing, validation, CORS and core unavailability.

## Development setup

```sh
npm install
export INTERNAL_SECRET='replace-with-at-least-32-random-characters'
export SELLER_TOKENS_JSON='{"development-token":{"sellerId":"seller-1"}}'
export ALLOWED_ORIGINS='http://localhost:3000'
npm run start:core
```

In another shell with the same variables:

```sh
npm run start:gateway
```

Run tests with `npm test`.

## API

- `GET /health`
- `GET /api/v1/marketplace/items?status=active`
- `GET /api/v1/marketplace/items/{id}`
- `POST /api/v1/marketplace/items` with `Authorization: Bearer <seller-token>` and JSON `{ "title": "Fresh tomatoes", "price": 25 }`

## Current boundary

The listing store is intentionally in memory for this branch experiment. Data disappears when the core restarts. Before production use, replace `listing-store.js` with the Java/MySQL service or a persistent repository, and replace the development token map with the platform's account authentication. Do not expose the core service publicly.
