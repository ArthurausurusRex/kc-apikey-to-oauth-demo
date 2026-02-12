import { UserManager, WebStorageStateStore, Log } from "oidc-client-ts";

// Active logs utiles en dev
Log.setLogger(console);
Log.setLevel(Log.DEBUG);

// À adapter selon ton KC local
const KEYCLOAK_ISSUER = "http://localhost:8080/realms/demo-";
const CLIENT_ID = "demo-web-spa";
const REDIRECT_URI = "http://localhost:5173/callback";
const POST_LOGOUT_REDIRECT_URI = "http://localhost:5173/";

export const userManager = new UserManager({
  authority: KEYCLOAK_ISSUER,
  client_id: CLIENT_ID,
  redirect_uri: REDIRECT_URI,
  post_logout_redirect_uri: POST_LOGOUT_REDIRECT_URI,
  response_type: "code",
  scope: "openid profile email",
  loadUserInfo: true,
  // En SPA: storage sessionStorage pour éviter collisions onglets
  userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  // PKCE auto (par défaut S256)
});

// Helpers
export async function login(extra = {}) {
  await userManager.signinRedirect({ extraQueryParams: extra });
}

export async function processCallback() {
  const user = await userManager.signinRedirectCallback();
  return user;
}

export async function logout() {
  await userManager.signoutRedirect();
}

export async function getUser() {
  return userManager.getUser();
}

export async function renew() {
  // silent renew (si tu mets une silent_redirect_uri)
  return userManager.signinSilent();
}