const express = require("express");
const crypto = require("crypto");
const fs = require("fs");
const path = require("path");

const app = express();

const cfgPath = process.env.LEGACY_CONFIG || path.join(__dirname, "legacy-keys.json");
const cfg = JSON.parse(fs.readFileSync(cfgPath, "utf-8"));

const TOKEN_URL = process.env.KEYCLOAK_TOKEN_URL || cfg.keycloakTokenUrl;
const CACHE_SAFETY_SECONDS = parseInt(process.env.CACHE_SAFETY_SECONDS || "15", 10);

const legacyByHash = new Map();
for (const entry of cfg.legacy || []) {
  if (entry && entry.apiKeySha256) legacyByHash.set(entry.apiKeySha256, entry);
}

// cacheKey -> { token, expMs }
const tokenCache = new Map();

function sha256Base64Url(s) {
  return crypto.createHash("sha256").update(s, "utf8").digest("base64url");
}

function nowMs() {
  return Date.now();
}

function fmtMs(ms) {
  if (ms < 1000) return `${ms}ms`;
  return `${(ms / 1000).toFixed(1)}s`;
}

function keyFingerprint(s) {
  // Never log secrets. This is just a stable identifier for debugging.
  return sha256Base64Url(s).slice(0, 10);
}

function cacheGet(cacheKey) {
  const v = tokenCache.get(cacheKey);
  if (!v) {
    console.log(`[cache] MISS cacheKey=${cacheKey}`);
    return null;
  }

  const remaining = v.expMs - nowMs();
  if (remaining <= 0) {
    console.log(`[cache] EXPIRED cacheKey=${cacheKey} (expired ${fmtMs(-remaining)} ago)`);
    tokenCache.delete(cacheKey);
    return null;
  }

  console.log(`[cache] HIT cacheKey=${cacheKey} (remaining ${fmtMs(remaining)})`);
  return v.token;
}

function cacheSet(cacheKey, token, expiresInSeconds) {
  const ttlSeconds = Math.max(0, expiresInSeconds - CACHE_SAFETY_SECONDS);
  const ttlMs = ttlSeconds * 1000;
  tokenCache.set(cacheKey, { token, expMs: nowMs() + ttlMs });
  console.log(`[cache] SET cacheKey=${cacheKey} ttl=${ttlSeconds}s (safety=${CACHE_SAFETY_SECONDS}s)`);
}

function parseHeader(xApiKey) {
  const idx = xApiKey.indexOf(":");
  if (idx > 0 && idx < xApiKey.length - 1) {
    return {
      kind: "new",
      clientId: xApiKey.slice(0, idx),
      clientSecret: xApiKey.slice(idx + 1),
    };
  }
  return { kind: "legacy", secret: xApiKey };
}

async function requestClientCredentialsToken(clientId, clientSecret) {
  const body = new URLSearchParams();
  body.set("grant_type", "client_credentials");
  body.set("client_id", clientId);
  body.set("client_secret", clientSecret);

  const started = nowMs();
  const res = await fetch(TOKEN_URL, {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body,
  });

  const text = await res.text();
  const elapsed = nowMs() - started;

  if (!res.ok) {
    console.log(`[kc] token request FAILED clientId=${clientId} status=${res.status} elapsed=${fmtMs(elapsed)} body=${text}`);
    const err = new Error(`Keycloak token failed: ${res.status}`);
    err.status = res.status;
    throw err;
  }

  const json = JSON.parse(text);
  console.log(`[kc] token request OK clientId=${clientId} expires_in=${json.expires_in}s elapsed=${fmtMs(elapsed)}`);

  if (!json.access_token || !json.expires_in) {
    throw new Error("Keycloak token response missing fields");
  }

  return { accessToken: json.access_token, expiresIn: json.expires_in };
}

// ext_authz endpoint - allow any method/path under /authorize for convenience
app.all("/authorize*", async (req, res) => {
  const xApiKey = req.header("x-api-key");
  if (!xApiKey) {
    console.log(`[authz] DENY reason=missing_x_api_key path=${req.path} method=${req.method}`);
    return res.status(401).send("missing x-api-key");
  }

  const parsed = parseHeader(xApiKey);

  let clientId, clientSecret, cacheKey;

  if (parsed.kind === "new") {
    clientId = parsed.clientId;
    clientSecret = parsed.clientSecret;
    cacheKey = `new:${clientId}:${sha256Base64Url(clientSecret)}`;

    console.log(
      `[authz] NEW keyFingerprint=${keyFingerprint(clientSecret)} clientId=${clientId} path=${req.path} method=${req.method}`
    );
  } else {
    const secret = parsed.secret;
    const legacyHash = sha256Base64Url(secret);
    const entry = legacyByHash.get(legacyHash);

    if (!entry || entry.enabled === false) {
      console.log(
        `[authz] LEGACY DENY reason=unknown_or_disabled keyHash=${legacyHash} path=${req.path} method=${req.method}`
      );
      return res.status(401).send("invalid api key");
    }

    clientId = entry.clientId;
    clientSecret = secret; // apiKey == secret
    cacheKey = `legacy:${legacyHash}`;

    console.log(
      `[authz] LEGACY keyFingerprint=${keyFingerprint(secret)} resolvedClientId=${clientId} path=${req.path} method=${req.method}`
    );
  }

  const cached = cacheGet(cacheKey);
  if (cached) {
    res.set("authorization", `Bearer ${cached}`);
    console.log(`[authz] ALLOW source=cache clientId=${clientId} cacheKey=${cacheKey}`);
    return res.status(200).send("ok");
  }

  try {
    const tok = await requestClientCredentialsToken(clientId, clientSecret);
    cacheSet(cacheKey, tok.accessToken, tok.expiresIn);
    res.set("authorization", `Bearer ${tok.accessToken}`);
    console.log(`[authz] ALLOW source=keycloak clientId=${clientId} cacheKey=${cacheKey}`);
    return res.status(200).send("ok");
  } catch (e) {
    console.log(`[authz] DENY reason=keycloak_token_failed clientId=${clientId} cacheKey=${cacheKey}`);
    return res.status(401).send("invalid client or credentials");
  }
});

app.get("/health", (req, res) => res.status(200).send("ok"));

const port = parseInt(process.env.PORT || "8080", 10);
app.listen(port, () => {
  console.log(`Tokenizer listening on :${port}`);
  console.log(`Token URL: ${TOKEN_URL}`);
  console.log(`Loaded ${legacyByHash.size} legacy key hash mappings from ${cfgPath}`);
  console.log(`Cache safety window: ${CACHE_SAFETY_SECONDS}s`);
});