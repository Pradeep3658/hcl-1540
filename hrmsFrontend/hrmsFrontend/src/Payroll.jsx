
import { useCallback, useEffect, useState } from 'react';

import {
  getPayrolls,
  getMyPayroll,
  createPayroll,
  deletePayroll
} from './api.js';

const formatMoney = (amount) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2
  }).format(Number(amount || 0));

const emptyForm = {
  employeeId: '',
  month: new Date().getMonth() + 1,
  year: new Date().getFullYear(),
  basicSalary: '',
  bonus: 0,
  deductions: 0
};

export default function Payroll({ employees = [], roles = [], employeeId }) {
  const canManage = roles.some(role => ['ADMIN', 'HR'].includes(role));
  const loadData = useCallback(
    () => canManage ? getPayrolls() : getMyPayroll(employeeId),
    [canManage, employeeId],
  );

  const [payrolls, setPayrolls] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [showForm, setShowForm] = useState(false);
  const [saving, setSaving] = useState(false);
  const [form, setForm] = useState({ ...emptyForm });

  const [month, setMonth] = useState(
    new Date().getMonth() + 1
  );

  const [year, setYear] = useState(
    new Date().getFullYear()
  );

  const loadPayrolls = async () => {
    setLoading(true);
    setError('');

    try {
      const data = await loadData();
      setPayrolls(data);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;

    const load = async () => {
      setLoading(true);
      setError('');

      try {
        const data = await loadData();
        if (active) setPayrolls(data);
      } catch (err) {
        if (active) setError(err.message);
      } finally {
        if (active) setLoading(false);
      }
    };

    load();
    return () => { active = false; };
  }, [loadData]);

  const filteredPayrolls = payrolls.filter(
    (p) =>
      Number(p.month) === Number(month) &&
      Number(p.year) === Number(year)
  );

  const totalPayroll = filteredPayrolls.reduce(
    (sum, p) => sum + Number(p.netSalary || 0), 0
  );

  const totalBonus = filteredPayrolls.reduce(
    (sum, p) => sum + Number(p.bonus || 0), 0
  );

  const totalDeductions = filteredPayrolls.reduce(
    (sum, p) => sum + Number(p.deductions || 0), 0
  );

  const employeeCount = new Set(
    filteredPayrolls.map(p => p.employeeId)
  ).size;

  const netSalary =
    Number(form.basicSalary || 0) +
    Number(form.bonus || 0) -
    Number(form.deductions || 0);

  const getEmployeeName = (id) => {
    const employee = employees.find(
      (e) => Number(e.id ?? e.employeeId) === Number(id)
    );

    return employee?.name || `Employee #${id}`;
  };

  const handleChange = (e) => {
    const { name, value } = e.target;

    setForm((previous) => ({
      ...previous,
      [name]: value
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');

    if (netSalary < 0) {
      setError('Net salary cannot be negative.');
      return;
    }

    setSaving(true);

    try {
      await createPayroll({
        employeeId: Number(form.employeeId),
        month: Number(form.month),
        year: Number(form.year),
        basicSalary: Number(form.basicSalary),
        bonus: Number(form.bonus),
        deductions: Number(form.deductions),
        netSalary: netSalary
      });

      setMonth(Number(form.month));
      setYear(Number(form.year));
      setShowForm(false);
      setForm({ ...emptyForm });

      await loadPayrolls();
      setNotice('Payroll generated successfully.');

    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id) => {

    if (!window.confirm('Delete this payroll record?')) {
      return;
    }

    setError('');
    setNotice('');

    try {
      await deletePayroll(id);
      await loadPayrolls();
      setNotice('Payroll deleted successfully.');
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="payroll-page">

      <div className="page-heading">

        <div>
          <h1>{canManage ? 'Payroll Management' : 'My Payroll'}</h1>
          <p className="page-subtitle">
            {canManage ? 'Manage monthly employee salary, bonuses and deductions.' : 'Review your monthly payroll records.'}
          </p>
        </div>

        <div className="heading-actions">

          <button
            className="button button-secondary"
            onClick={loadPayrolls}
            disabled={loading}
          >
            Refresh
          </button>

          {canManage && <button
            className="button button-primary"
            onClick={() => {
              setForm({ ...emptyForm, month, year });
              setShowForm(!showForm);
            }}
          >
            + Generate Payroll
          </button>}

        </div>

      </div>

      {error && (
        <p style={{ color: '#dc2626' }}>{error}</p>
      )}

      {notice && (
        <p style={{ color: '#15803d' }}>{notice}</p>
      )}

      <div className="stats-grid">

        {[
          ['Total payroll', formatMoney(totalPayroll)],
          ['Employees in payroll', employeeCount],
          ['Total bonus', formatMoney(totalBonus)],
          ['Total deductions', formatMoney(totalDeductions)]
        ].map(([label, value]) => (

          <div className="panel" key={label}
               style={{ padding: '24px' }}>
            <p className="page-subtitle">{label}</p>
            <h2 style={{ marginTop: '12px' }}>
              {value}
            </h2>
          </div>

        ))}

      </div>

      {showForm && (

        <section className="panel"
                 style={{ padding: '24px', marginTop: '24px' }}>

          <h2>Generate Employee Payroll</h2>

          <form
            onSubmit={handleSubmit}
            style={{
              display: 'grid',
              gap: '16px',
              marginTop: '20px'
            }}
          >

            <label>
              Employee
              <select
                name="employeeId"
                value={form.employeeId}
                onChange={handleChange}
                required
              >
                <option value="">Select employee</option>

                {employees.map((employee) => (
                  <option
                    key={employee.id ?? employee.employeeId}
                    value={employee.id ?? employee.employeeId}
                  >
                    {employee.name}
                  </option>
                ))}

              </select>
            </label>

            <label>
              Month
              <input
                type="number"
                name="month"
                min="1"
                max="12"
                value={form.month}
                onChange={handleChange}
                required
              />
            </label>

            <label>
              Year
              <input
                type="number"
                name="year"
                min="2000"
                max="2100"
                value={form.year}
                onChange={handleChange}
                required
              />
            </label>

            <label>
              Monthly Basic Salary (₹)
              <input
                type="number"
                name="basicSalary"
                min="0"
                step="0.01"
                value={form.basicSalary}
                onChange={handleChange}
                required
              />
            </label>

            <label>
              Bonus (₹)
              <input
                type="number"
                name="bonus"
                min="0"
                step="0.01"
                value={form.bonus}
                onChange={handleChange}
                required
              />
            </label>

            <label>
              Deductions (₹)
              <input
                type="number"
                name="deductions"
                min="0"
                step="0.01"
                value={form.deductions}
                onChange={handleChange}
                required
              />
            </label>

            <h3>
              Net Salary: {formatMoney(netSalary)}
            </h3>

            <div className="heading-actions">

              <button
                type="button"
                className="button button-secondary"
                onClick={() => setShowForm(false)}
              >
                Cancel
              </button>

              <button
                type="submit"
                className="button button-primary"
                disabled={saving}
              >
                {saving ? 'Saving...' : 'Save Payroll'}
              </button>

            </div>

          </form>

        </section>

      )}

      <section
        className="panel table-panel"
        style={{ marginTop: '24px', padding: '24px' }}
      >

        <div className="page-heading">

          <h2>Payroll Records</h2>

          <div className="heading-actions">

            <select
              value={month}
              onChange={(e) => setMonth(Number(e.target.value))}
            >

              {[
                'January', 'February', 'March',
                'April', 'May', 'June',
                'July', 'August', 'September',
                'October', 'November', 'December'
              ].map((name, index) => (
                <option key={name} value={index + 1}>
                  {name}
                </option>
              ))}

            </select>

            <input
              type="number"
              min="2000"
              max="2100"
              value={year}
              onChange={(e) => setYear(Number(e.target.value))}
              style={{ width: '90px' }}
            />

          </div>

        </div>

        {loading ? (

          <p>Loading payroll records...</p>

        ) : filteredPayrolls.length === 0 ? (

          <p>No payroll records for this month.</p>

        ) : (

          <div style={{ overflowX: 'auto' }}>

            <table style={{ width: '100%' }}>

              <thead>
                <tr>
                  <th>Employee</th>
                  <th>Monthly Basic Salary</th>
                  <th>Bonus</th>
                  <th>Deductions</th>
                  <th>Net Salary</th>
                  {canManage && <th>Action</th>}
                </tr>
              </thead>

              <tbody>

                {filteredPayrolls.map((payroll) => (

                  <tr key={payroll.id}>

                    <td>
                      {getEmployeeName(payroll.employeeId)}
                    </td>

                    <td>
                      {formatMoney(payroll.basicSalary)}
                    </td>

                    <td>
                      {formatMoney(payroll.bonus)}
                    </td>

                    <td>
                      {formatMoney(payroll.deductions)}
                    </td>

                    <td style={{
                      color: '#15803d',
                      fontWeight: 600
                    }}>
                      {formatMoney(payroll.netSalary)}
                    </td>

                    {canManage && <td>
                      <button
                        className="button button-secondary"
                        style={{ color: '#dc2626' }}
                        onClick={() => handleDelete(payroll.id)}
                      >
                        Delete
                      </button>
                    </td>}

                  </tr>

                ))}

              </tbody>

            </table>

          </div>

        )}

      </section>

    </div>
  );
}
