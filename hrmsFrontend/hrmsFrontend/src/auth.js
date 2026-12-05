import { InMemoryWebStorage, UserManager, WebStorageStateStore } from 'oidc-client-ts';

const authUrl = (import.meta.env.VITE_AUTH_URL || 'http://localhost:8083').replace(/\/+$/, '');
const redirectUri = `${window.location.origin}/login/callback`;

export const authManager = new UserManager({
  authority: authUrl,
  client_id: import.meta.env.VITE_OIDC_CLIENT_ID || 'peopledesk-react',
  redirect_uri: redirectUri,
  post_logout_redirect_uri: `${window.location.origin}/login`,
  response_type: 'code',
  scope: 'openid profile',
  loadUserInfo: false,
  automaticSilentRenew: false,
  userStore: new WebStorageStateStore({ store: new InMemoryWebStorage() }),
  stateStore: new WebStorageStateStore({ store: window.sessionStorage }),
});

export async function loadCurrentAccount(user) {
  if (!user?.access_token || user.expired) return null;
  const response = await fetch(`${authUrl}/api/me`, {
    headers: { Authorization: `Bearer ${user.access_token}` },
  });
  if (!response.ok) throw new Error(response.status === 401 ? 'Your session expired. Please sign in again.' : 'Could not load your account.');
  return response.json();
}

