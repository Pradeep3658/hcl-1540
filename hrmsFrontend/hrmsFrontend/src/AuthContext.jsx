import { useCallback, useEffect, useMemo, useState } from 'react';
import { authManager, loadCurrentAccount } from './auth.js';
import { AuthContext } from './authContext.js';

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [account, setAccount] = useState(null);
  const [ready, setReady] = useState(false);

  const completeLogin = useCallback(async () => {
    const session = await authManager.signinRedirectCallback();
    const current = await loadCurrentAccount(session);
    setUser(session); setAccount(current);
    return current;
  }, []);
  const logout = useCallback(async () => {
    const idToken = user?.id_token;
    setUser(null); setAccount(null);
    if (idToken) await authManager.signoutRedirect({ id_token_hint: idToken });
    else window.location.assign('/login');
  }, [user]);

  useEffect(() => {
    let active = true;
    authManager.getUser().then(async (session) => {
      if (session && !session.expired) {
        try {
          const current = await loadCurrentAccount(session);
          if (active) { setUser(session); setAccount(current); }
        } catch {
          await authManager.removeUser();
        }
      }
    }).finally(() => { if (active) setReady(true); });
    const expired = () => { setUser(null); setAccount(null); void authManager.removeUser(); };
    window.addEventListener('auth-expired', expired);
    return () => { active = false; window.removeEventListener('auth-expired', expired); };
  }, []);

  const value = useMemo(() => ({
    user,
    account,
    ready,
    roles: account?.roles || [],
    login: () => authManager.signinRedirect(),
    logout,
    completeLogin,
  }), [user, account, ready, logout, completeLogin]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
