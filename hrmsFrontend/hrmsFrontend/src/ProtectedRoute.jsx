import { Navigate } from 'react-router-dom';
import { useAuth } from './authContext.js';

export default function ProtectedRoute({ children, roles }) {
  const { user, ready, roles: granted } = useAuth();
  if (!ready) return <main className="login-shell"><p>Loading workspace…</p></main>;
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.some((role) => granted.includes(role))) return <Navigate to="/forbidden" replace />;
  return children;
}
