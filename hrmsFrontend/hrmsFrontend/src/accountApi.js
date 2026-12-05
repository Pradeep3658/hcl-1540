import { authManager } from './auth.js';

const authUrl = (import.meta.env.VITE_AUTH_URL || 'http://localhost:8083').replace(/\/+$/, '');

async function accountRequest(path, options = {}) {
  const session = await authManager.getUser();
  if (!session || session.expired) {
    window.dispatchEvent(new Event('auth-expired'));
    throw new Error('Your session expired. Please sign in again.');
  }
  const response = await fetch(`${authUrl}${path}`, {
    ...options,
    headers: {
      Authorization: `Bearer ${session.access_token}`,
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...options.headers,
    },
  });
  if (response.status === 401) window.dispatchEvent(new Event('auth-expired'));
  if (!response.ok) throw new Error(response.status === 403 ? 'Administrator access is required.' : `Account request failed (${response.status}).`);
  return response.status === 204 ? null : response.json();
}

export const getAccounts = () => accountRequest('/api/admin/accounts');
export const createAccount = (account) => accountRequest('/api/admin/accounts', { method: 'POST', body: JSON.stringify(account) });
export const setAccountEnabled = (id, enabled) => accountRequest(`/api/admin/accounts/${id}/enabled`, { method: 'PATCH', body: JSON.stringify({ enabled }) });
export const setAccountRole = (id, role, employeeId) => accountRequest(`/api/admin/accounts/${id}/role`, { method: 'PATCH', body: JSON.stringify({ role, employeeId: role === 'EMPLOYEE' ? Number(employeeId) : null }) });
