import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { registerAccount } from './accountApi.js';
import { signupError } from './signupValidation.js';

export default function SignupPage() {
  const [error, setError] = useState('');
  const [visible, setVisible] = useState(false);
  const [loading, setLoading] = useState(false);
  const navigate = useNavigate();

  async function submit(event) {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(event.currentTarget));
    const invalid = signupError(data);
    setError(invalid);
    if (invalid) return;

    setLoading(true);
    try {
      await registerAccount({ ...data, fullName: data.fullName.trim(), email: data.email.trim() });
      navigate('/login', { replace: true, state: { registered: true } });
    } catch (failure) {
      setError(failure instanceof TypeError ? 'Unable to reach PeopleDesk. Check your connection and try again.' : failure.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="login-shell">
      <section className="login-card">
        <span className="brand-mark">P</span>
        <p className="eyebrow">PEOPLEDESK HRMS</p>
        <h1>Create your account</h1>
        <p>Explore PeopleDesk in your own demo workspace. Use fictional information for employee records.</p>
        <form className="signup-form" onSubmit={submit} aria-busy={loading}>
          <fieldset disabled={loading}>
            <label htmlFor="signup-name">Full name</label>
            <input id="signup-name" name="fullName" autoComplete="name" maxLength={120} required />
            <label htmlFor="signup-email">Email</label>
            <input id="signup-email" name="email" type="email" autoComplete="email" maxLength={190} required />
            <label htmlFor="signup-password">Password</label>
            <input id="signup-password" name="password" type={visible ? 'text' : 'password'} autoComplete="new-password" aria-describedby="signup-password-help" minLength={14} maxLength={72} required />
            <small id="signup-password-help">At least 14 characters and at most 72 UTF-8 bytes.</small>
            <label htmlFor="signup-confirm">Confirm password</label>
            <input id="signup-confirm" name="confirmPassword" type={visible ? 'text' : 'password'} autoComplete="new-password" maxLength={72} required />
            <button className="signup-toggle" type="button" aria-pressed={visible} onClick={() => setVisible(!visible)}>Show passwords</button>
            {error && <p className="login-error" role="alert">{error}</p>}
            <button className="button button-primary" type="submit">{loading ? 'Creating account...' : 'Create account'}</button>
          </fieldset>
        </form>
        <small>Already have an account? <Link to="/login">Sign in</Link></small>
      </section>
    </main>
  );
}
