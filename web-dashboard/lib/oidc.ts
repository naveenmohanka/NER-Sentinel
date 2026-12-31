import { UserManager, WebStorageStateStore, type User } from "oidc-client-ts";
import { setAccessToken } from "./sentinel-api";

const authority = process.env.NEXT_PUBLIC_OIDC_AUTHORITY?.trim();
const clientId = process.env.NEXT_PUBLIC_OIDC_CLIENT_ID?.trim();
const scope = process.env.NEXT_PUBLIC_OIDC_SCOPE?.trim() || "openid";
export const oidcConfigured = Boolean(authority && clientId);

let manager: UserManager | undefined;
let callback: Promise<User> | undefined;

export function getOidcManager(): UserManager {
  if (!oidcConfigured || typeof window === "undefined") throw new Error("OIDC is not configured");
  if (!manager) {
    const issuer = new URL(authority!);
    if (issuer.protocol !== "https:" && !(issuer.protocol === "http:" &&
      ["localhost", "127.0.0.1", "[::1]"].includes(issuer.hostname))) {
      throw new Error("OIDC authority must use HTTPS");
    }
    manager = new UserManager({
      authority: authority!, client_id: clientId!,
      redirect_uri: window.location.origin + "/auth/callback",
      response_type: "code", scope,
      automaticSilentRenew: false, monitorSession: false,
      stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
      userStore: new WebStorageStateStore({ store: window.sessionStorage }),
    });
  }
  return manager;
}

export function completeSignin(): Promise<User> {
  // React may mount the callback twice in development. Exchange the code once.
  if (!callback) callback = getOidcManager().signinRedirectCallback();
  return callback;
}

export function applyUser(user: User | null) {
  setAccessToken(user && !user.expired ? user.access_token : "");
}
