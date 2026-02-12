# API Key → JWT Migration Demo (Envoy + Tokenizer + Keycloak)

> This README was written with the help of an AI assistant.

This repository contains a **demonstrator** showing how to migrate from a legacy **API key** authorization scheme to **JWT** (issued by **Keycloak**) **without requiring legacy clients to change**.

The core idea is to keep accepting `x-api-key` at the edge, but internally **upgrade** requests by injecting `Authorization: Bearer <JWT>` before forwarding to the backend.

---

## High-level goals

- Keep legacy clients unchanged: they only send `x-api-key: <opaque_key>`
- Support new integrations with a modern format in the same header: `x-api-key: <client_id>:<client_secret>`
- Use Keycloak as the issuer of JWT access tokens (OAuth2 `client_credentials`)
- Validate JWTs **offline** on the backend using Keycloak JWKS
- Keep the demo simple (in-memory cache, legacy mapping file)

---

## Architecture

- **Envoy** (gateway): receives requests from clients and calls an external authorizer
- **Tokenizer** (Node/Express): converts API keys into Keycloak JWTs, caches tokens, returns an injected `Authorization` header to Envoy
- **Keycloak**: issues JWTs via `/token` using `client_credentials`
- **Upstream** (demo backend): returns headers so you can confirm JWT injection

### Flow (legacy vs modern)

1. Client → Envoy with `x-api-key`
2. Envoy → Tokenizer via `ext_authz` (forwards `x-api-key`)
3. Tokenizer decides:
   - **Modern**: if `x-api-key` contains `:` → parse `client_id` and `client_secret`
   - **Legacy**: otherwise → compute hash of the key and use `legacy-keys.json` to find the Keycloak `client_id`
4. Tokenizer calls Keycloak `/token` with:
   - `grant_type=client_credentials`
   - `client_id=...`
   - `client_secret=...`
5. Tokenizer caches the JWT for ~5 minutes (minus a safety margin)
6. Tokenizer returns `200 OK` to Envoy and provides `Authorization: Bearer <JWT>` as a response header
7. Envoy forwards to upstream with `Authorization` injected

---

## Repository structure

- `envoy/`
  - Envoy config (`envoy.yaml`)
  - Responsible for: calling tokenizer (ext_authz) + forwarding to upstream

- `tokenizer/`
  - Node/Express service
  - Responsible for: parsing `x-api-key`, legacy mapping lookup, calling Keycloak `/token`, in-memory caching, returning `Authorization`

- `upstream/`
  - Demo backend exposing `/ping`
  - Responsible for: showing what headers are received (to verify JWT injection)

- `keycloak-custo/` (optional)
  - Keycloak extensions (SPIs), only needed if you are experimenting with Keycloak customization
  - Not required for the tokenizer-based demo path

---

## Prerequisites

- Docker + Docker Compose
- `curl` (optional: `jq`)
- No local Node install required (Node runs in containers), but having Node locally helps for hashing one-liners.

---

## Start the demo

From the repository root:

```bash
docker compose up -d
docker compose logs -f envoy tokenizer keycloak
```

Ports:
- Keycloak: `http://localhost:8080`
- Envoy entrypoint: `http://localhost:10000`
- Tokenizer (debug/health if exposed): `http://localhost:18080`
- Upstream (direct): `http://localhost:18081`

---

## Keycloak setup

### Import the sample realm (recommended)

A sample realm export JSON can be imported into Keycloak (realm name is expected to be `demo`).

1. Open Keycloak: `http://localhost:8080`
2. Login: `admin / admin` (from `docker-compose.yml`)
3. Create realm → **Import** → select the realm JSON
4. Confirm realm name matches what the tokenizer uses (default: `demo`)

Tokenizer expects (inside Docker network):
- `http://keycloak:8080/realms/demo/protocol/openid-connect/token`

If your realm name differs, update the environment variable in `docker-compose.yml`:

```yaml
KEYCLOAK_TOKEN_URL: "http://keycloak:8080/realms/<your-realm>/protocol/openid-connect/token"
```

### Client configuration required
For each integration client used with `client_credentials`:
- Confidential client (client authentication ON)
- Service accounts enabled

---

## Legacy mapping file (hash → client_id)

Legacy clients do not send a `client_id`, so the tokenizer uses a small mapping file to resolve which Keycloak client to use.

File: `tokenizer/legacy-keys.json`

Example:

```json
{
  "realm": "demo",
  "keycloakTokenUrl": "http://keycloak:8080/realms/demo/protocol/openid-connect/token",
  "legacy": [
    {
      "apiKeySha256": "BASE64URL_SHA256_OF_LEGACY_KEY",
      "clientId": "legacy-merchant",
      "enabled": true
    }
  ]
}
```

### Compute `apiKeySha256`
This must match Node’s `sha256(...).digest("base64url")`:

```bash
node -e "console.log(require('crypto').createHash('sha256').update(process.argv[1],'utf8').digest('base64url'))" "LEGACY_SECRET_ABC123"
```

Put the output in `apiKeySha256`, then restart tokenizer:

```bash
docker compose restart tokenizer
docker compose logs -f tokenizer
```

> Note: SHA-256 is used here for demo simplicity. For production, prefer `HMAC-SHA256(pepper, api_key)` to prevent membership testing if the mapping file leaks.

---

## Test requests

### 1) Legacy integration request
Legacy clients send only the opaque key:

```bash
curl -s http://localhost:10000/ping \
  -H "x-api-key: LEGACY_SECRET_ABC123"
```

Expected:
- HTTP 200
- JSON includes `authorization` containing `Bearer <JWT>`

### 2) Modern integration request
Modern clients send `client_id:client_secret` in the same header:

```bash
curl -s http://localhost:10000/ping \
  -H "x-api-key: legacy-merchant:<CLIENT_SECRET>"
```

Expected:
- HTTP 200
- JSON includes bearer token

---

## Token caching

- Keycloak access tokens are configured for 5 minutes in the realm export (`accessTokenLifespan: 300`)
- Tokenizer caches tokens in memory using:
  - TTL ≈ `expires_in - CACHE_SAFETY_SECONDS`
- This prevents calling Keycloak for every request.

To observe cache behavior:
```bash
docker compose logs -f tokenizer
```

---

## Troubleshooting

### Envoy returns 401 / upstream response has no Authorization
- Check tokenizer logs for Keycloak token call failures
- Confirm Envoy ext_authz allows injecting the `authorization` header upstream

### Keycloak returns `invalid_client`
- Ensure the client exists in the correct realm
- Ensure client is confidential and enabled
- Ensure service accounts are enabled
- Ensure the secret matches the one used by the client/tokenizer

### Realm mismatch
Update `KEYCLOAK_TOKEN_URL` to match your realm name.

---

## Notes / limitations (demo scope)

- Legacy mapping is file-based (should become a datastore in production)
- In-memory cache only (multi-replica production would likely need distributed caching)
- Secrets handling is simplified for demo purposes

---