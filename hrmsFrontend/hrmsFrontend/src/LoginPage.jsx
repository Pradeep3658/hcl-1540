import { useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from './authContext.js';

export default function LoginPage() {
  const { user, ready, login, completeLogin } = useAuth();
  const [error, setError] = useState('');
  const callbackHandled = useRef(false);
  const navigate = useNavigate();
  const { state } = useLocation();
  const callback = window.location.pathname === '/login/callback';

  useEffect(() => {
    if (!callback || callbackHandled.current) return;
    callbackHandled.current = true;
    completeLogin().then(() => navigate('/dashboard', { replace: true }))
      .catch(() => setError('Sign-in could not be completed. Please try again.'));
  }, [callback, completeLogin, navigate]);

  if (!ready) return <main className="login-shell"><p>Loading secure sign-in…</p></main>;
  if (user && !callback) return <Navigate to="/dashboard" replace />;

  return (
    <main className="login-shell">
      <section className="login-card">
        <span className="brand-mark">P</span>
        <p className="eyebrow">PEOPLEDESK HRMS</p>
        <h1>Welcome back</h1>
        <p>Sign in securely to continue to your workspace.</p>
        {state?.registered && <p role="status">Your demo workspace is ready. Continue to sign in.</p>}
        {error && <p role="alert" className="login-error">{error}</p>}
        {callback
          ? <p role="status">Completing secure sign-in…</p>
          : <button className="button button-primary" onClick={() => login().catch(() => setError('Unable to connect to secure sign-in.'))}>Continue to sign in</button>}
        {!callback && <small>Don't have an account? <Link to="/register">Sign up</Link></small>}
      </section>
    </main>
  );
}
