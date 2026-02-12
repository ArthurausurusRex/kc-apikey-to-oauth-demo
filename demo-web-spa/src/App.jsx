import React, { useEffect, useState } from "react";
import { getUser, login, processCallback, logout } from "./oidc.js";

const API_BASE = "http://localhost:3000"; // adapte si tu as une API locale

function TokenPretty({ token, title }) {
  if (!token) return null;
  try {
    const payload = JSON.parse(atob(token.split(".")[1]));
    return (
      <div style={{ background: "#f6f6f6", padding: 12, borderRadius: 8, fontFamily: "monospace", fontSize: 12 }}>
        <div style={{ fontWeight: 600, marginBottom: 6 }}>{title}</div>
        <pre style={{ margin: 0 }}>{JSON.stringify(payload, null, 2)}</pre>
      </div>
    );
  } catch (e) {
    return null;
  }
}

export default function App() {
  const [user, setUser] = useState(null);
  const [apiMsg, setApiMsg] = useState("");

  useEffect(() => {
    const url = new URL(window.location.href);
    if (url.pathname === "/callback") {
      processCallback()
        .then((u) => {
          setUser(u);
          window.history.replaceState({}, "", "/");
        })
        .catch((e) => console.error("callback error", e));
    } else {
      getUser().then((u) => setUser(u));
    }
  }, []);

  async function callApi(path) {
    setApiMsg("...");
    const u = await getUser();
    if (!u) {
      setApiMsg("Not authenticated.");
      return;
    }
    try {
      const res = await fetch(`${API_BASE}${path}`, {
        headers: { Authorization: `Bearer ${u.access_token}` },
      });
      const text = await res.text();
      setApiMsg(`${res.status} ${res.statusText} — ${text}`);
    } catch (e) {
      setApiMsg(`Fetch error: ${e.message}`);
    }
  }

  const idToken = user?.id_token;
  const accessToken = user?.access_token;

  return (
    <div style={{ maxWidth: 900, margin: "30px auto", padding: 16, fontFamily: "Inter, system-ui, Arial" }}>
      <h1>Keycloak SPA — Authorization Code + PKCE</h1>

      <section style={{ marginTop: 20 }}>
        <h2>Session</h2>
        {user ? (
          <>
            <p>Connected as <strong>{user.profile?.preferred_username || user.profile?.email}</strong></p>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
              <button onClick={() => logout()} style={{ padding: "8px 12px" }}>Logout</button>
              <button onClick={() => callApi("/profile")} style={{ padding: "8px 12px" }}>GET /profile</button>
              <button onClick={() => callApi("/sensitive")} style={{ padding: "8px 12px" }}>GET /sensitive</button>
            </div>
            <p style={{ minHeight: 24, marginTop: 8 }}>API: {apiMsg}</p>
          </>
        ) : (
          <>
            <p>Not authenticated</p>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
              <button onClick={() => login()} style={{ padding: "8px 12px" }}>
                Login (default)
              </button>
              <button onClick={() => login({ acr_values: "loa2" })} style={{ padding: "8px 12px" }}>
                Login (request acr=loa2)
              </button>
            </div>
          </>
        )}
      </section>

      <section style={{ marginTop: 20 }}>
        <h2>Tokens</h2>
        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 12 }}>
          <TokenPretty token={idToken} title="ID Token" />
          <TokenPretty token={accessToken} title="Access Token" />
        </div>
      </section>
    </div>
  );
}