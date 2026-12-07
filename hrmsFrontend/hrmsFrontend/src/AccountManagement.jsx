import { useCallback, useEffect, useState } from 'react';
import { createAccount, getAccounts, setAccountEnabled, setAccountRole } from './accountApi.js';

const emptyAccount = { email: '', initialPassword: '', role: 'HR', employeeId: '' };

export default function AccountManagement({ demoWorkspace }) {
  const [accounts, setAccounts] = useState([]);
  const [form, setForm] = useState(emptyAccount);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);

  const refresh = useCallback(async () => {
    setError('');
    try { setAccounts(await getAccounts()); }
    catch (requestError) { setError(requestError.message); }
  }, []);

  useEffect(() => {
    let active = true;
    getAccounts().then(data => { if (active) setAccounts(data); })
      .catch(requestError => { if (active) setError(requestError.message); });
    return () => { active = false; };
  }, []);

  async function submit(event) {
    event.preventDefault(); setError(''); setNotice('');
    if (demoWorkspace && !form.email.trim().toLowerCase().endsWith('.invalid')) {
      setError('Use a fictional email domain ending in .invalid.');
      return;
    }
    setBusy(true);
    try {
      await createAccount({
        ...form,
        email: form.email.trim(),
        employeeId: form.role === 'EMPLOYEE' ? Number(form.employeeId) : null,
      });
      setForm(emptyAccount); setNotice('Account provisioned. Share the initial password through an approved secure channel.');
      await refresh();
    } catch (requestError) { setError(requestError.message); }
    finally { setBusy(false); }
  }

  async function toggle(account) {
    try { await setAccountEnabled(account.id, !account.enabled); await refresh(); }
    catch (requestError) { setError(requestError.message); }
  }

  async function changeRole(account, role) {
    const employeeId = role === 'EMPLOYEE'
      ? window.prompt('Enter the existing employee ID to link to this account:', account.employeeId || '')
      : null;
    if (role === 'EMPLOYEE' && !employeeId) return;
    try { await setAccountRole(account.id, role, employeeId); await refresh(); }
    catch (requestError) { setError(requestError.message); }
  }

  return (
    <div className="page-content">
      <div className="page-heading"><div><p className="eyebrow">ADMINISTRATION</p><h1>Account management</h1><p className="page-subtitle">Provision and manage sign-in accounts.</p></div></div>
      {error && <p role="alert" className="alert alert-error">{error}</p>}
      {notice && <p role="status" className="inline-notice">{notice}</p>}
      <section className="panel table-panel">
        <h2>Provision account</h2>
        <form onSubmit={submit} className="form-grid">
          <label className="form-field"><span>{demoWorkspace ? 'Fictional email' : 'Work email'}</span><input type="email" placeholder={demoWorkspace ? 'person@example.invalid' : undefined} maxLength="190" required value={form.email} onChange={event => setForm({ ...form, email: event.target.value })} /></label>
          <label className="form-field"><span>Temporary password (14–72 UTF-8 bytes)</span><input type="password" autoComplete="new-password" minLength="14" maxLength="72" required value={form.initialPassword} onChange={event => setForm({ ...form, initialPassword: event.target.value })} /></label>
          <label className="form-field"><span>Role</span><select value={form.role} onChange={event => setForm({ ...form, role: event.target.value })}><option>HR</option><option>EMPLOYEE</option><option>ADMIN</option></select></label>
          {form.role === 'EMPLOYEE' && <label className="form-field"><span>Employee ID</span><input type="number" min="1" required value={form.employeeId} onChange={event => setForm({ ...form, employeeId: event.target.value })} /></label>}
          <button className="button button-primary" type="submit" disabled={busy}>{busy ? 'Provisioning…' : 'Create account'}</button>
        </form>
      </section>
      <section className="panel table-panel" style={{ marginTop: 24 }}>
        <div className="table-toolbar"><h2>Accounts <span className="count-pill">{accounts.length}</span></h2><button className="button button-secondary" onClick={refresh}>Refresh</button></div>
        <div className="table-scroll"><table><thead><tr><th>EMAIL</th><th>ROLE</th><th>EMPLOYEE ID</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>
          {accounts.map(account => <tr key={account.id}><td>{account.email}</td><td><select aria-label={`Role for ${account.email}`} value={account.role} onChange={event => changeRole(account, event.target.value)}><option>ADMIN</option><option>HR</option><option>EMPLOYEE</option></select></td><td>{account.employeeId ?? '—'}</td><td>{account.enabled ? 'Enabled' : 'Disabled'}</td><td><button className="button button-secondary" onClick={() => toggle(account)}>{account.enabled ? 'Disable' : 'Enable'}</button></td></tr>)}
        </tbody></table></div>
      </section>
    </div>
  );
}
