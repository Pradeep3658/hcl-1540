
import Payroll from './Payroll.jsx';
import AccountManagement from './AccountManagement.jsx';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getAttendanceStats, getLocalDateString, validateAttendanceTimes } from './attendanceStats.js';
import { useAuth } from './authContext.js';

import {
  createEmployee,
  createAttendance,
  deleteEmployee,
  deleteAttendance,
  getEmployees,
  getMyEmployee,
  getAttendance,
  getEmployeeAttendance,
  updateEmployee,
  updateAttendance,
} from './api.js';

// ========================================
// DEFAULT VALUES
// ========================================

const today = getLocalDateString;

const emptyEmployee = {
  name: '',
  email: '',
  department: '',
  designation: '',
  techStack: '',
  salary: '',
};

const emptyAttendance = {
  employeeId: '',
  attendanceDate: today(),
  status: 'PRESENT',
  checkInTime: '',
  checkOutTime: '',
};

const fetchData = (account, roles) => {
  const employeeOnly = roles.includes('EMPLOYEE') && !roles.some(role => ['ADMIN', 'HR'].includes(role));
  return employeeOnly
    ? Promise.all([getMyEmployee(), getEmployeeAttendance(account.employeeId)]).then(([employee, rows]) => [[employee], rows])
    : Promise.all([getEmployees(), getAttendance()]);
};

// ========================================
// MAIN DASHBOARD COMPONENT
// ========================================

function Dashboard() {

  const { account, roles, logout } = useAuth();
  const canManage = roles.some(role => ['ADMIN', 'HR'].includes(role));

  const [employees, setEmployees] = useState([]);
  const [attendance, setAttendance] = useState([]);
  const [activeView, setActiveView] = useState('overview');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [dialog, setDialog] = useState(null);
  const [saving, setSaving] = useState(false);

  // ========================================
  // LOAD BACKEND DATA
  // ========================================

  const loadData = useCallback(async () => {

    setLoading(true);
    setError('');

    try {
      const [employeeRows, attendanceRows] = await fetchData(account, roles);

      setEmployees(employeeRows);
      setAttendance(attendanceRows);

    } catch (requestError) {
      setError(requestError.message);

    } finally {
      setLoading(false);
    }

  }, [account, roles]);

  useEffect(() => {

    let cancelled = false;

    const loadInitialData = async () => {

      try {
        const [employeeRows, attendanceRows] = await fetchData(account, roles);

        if (!cancelled) {
          setEmployees(employeeRows);
          setAttendance(attendanceRows);
        }

      } catch (requestError) {

        if (!cancelled) {
          setError(requestError.message);
        }

      } finally {

        if (!cancelled) {
          setLoading(false);
        }
      }
    };

    void loadInitialData();

    return () => {
      cancelled = true;
    };

  }, [account, roles]);

  useEffect(() => {

    if (!notice) return undefined;

    const timer = window.setTimeout(
      () => setNotice(''),
      3500
    );

    return () => window.clearTimeout(timer);

  }, [notice]);

  // ========================================
  // DASHBOARD STATISTICS
  // ========================================

  const employeesById = useMemo(
    () => new Map(
      employees.map(employee => [employee.id, employee])
    ),
    [employees]
  );

  const { totalEmployees, presentToday, notMarked, attendanceRate } = getAttendanceStats(
    employees, attendance, today()
  );

  const filteredEmployees = employees.filter(employee =>
    [
      employee.name,
      employee.email,
      employee.department,
      employee.designation
    ]
      .filter(Boolean)
      .some(value =>
        value.toLowerCase().includes(query.toLowerCase())
      )
  );

  const filteredAttendance = attendance.filter(record => {

    const employee = employeesById.get(record.employeeId);

    return [
      employee?.name,
      record.status,
      record.attendanceDate
    ]
      .filter(Boolean)
      .some(value =>
        value.toLowerCase().includes(query.toLowerCase())
      );

  });

  // ========================================
  // EMPLOYEE FORM
  // ========================================

  const openEmployeeForm = (employee = null) => {

    setDialog({
      type: 'employee',
      item: employee,

      values: employee
        ? {
            name: employee.name ?? '',
            email: employee.email ?? '',
            department: employee.department ?? '',
            designation: employee.designation ?? '',
            techStack: employee.techStack ?? '',
            salary: employee.salary ?? '',
          }
        : { ...emptyEmployee },
    });

  };

  // ========================================
  // ATTENDANCE FORM
  // ========================================

  const openAttendanceForm = (record = null) => {

    setDialog({
      type: 'attendance',
      item: record,

      values: record
        ? {
            employeeId: String(record.employeeId),
            attendanceDate: record.attendanceDate,
            status: record.status,
            checkInTime: record.checkInTime ?? '',
            checkOutTime: record.checkOutTime ?? '',
          }
        : {
            ...emptyAttendance,
            employeeId: employees.length
              ? String(employees[0].id)
              : '',
          },
    });

  };

  const closeDialog = () => setDialog(null);

  const updateFormValue = event => {

    const { name, value } = event.target;

    setDialog(current => ({
      ...current,
      values: {
        ...current.values,
        [name]: value
      },
    }));

  };

  // ========================================
  // CREATE AND UPDATE RECORDS
  // ========================================

  const submitDialog = async event => {

    event.preventDefault();
    if (dialog.type === 'attendance') {
      const validationError = validateAttendanceTimes(dialog.values);
      if (validationError) {
        setError(validationError);
        return;
      }
    }
    setSaving(true);

    try {

      if (dialog.type === 'employee') {

        const values = {
          ...dialog.values,
          salary: Number(dialog.values.salary),
        };

        if (dialog.item) {

          await updateEmployee(dialog.item.id, values);
          setNotice('Employee details updated.');

        } else {

          await createEmployee(values);
          setNotice('Employee added.');

        }

      } else {

        const values = {
          ...dialog.values,

          employeeId: Number(dialog.values.employeeId),

          checkInTime:
            dialog.values.status === 'PRESENT'
              ? dialog.values.checkInTime || null
              : null,

          checkOutTime:
            dialog.values.status === 'PRESENT'
              ? dialog.values.checkOutTime || null
              : null,
        };

        if (dialog.item) {

          await updateAttendance(dialog.item.id, values);
          setNotice('Attendance updated.');

        } else {

          await createAttendance(values);
          setNotice('Attendance recorded.');

        }
      }

      closeDialog();
      await loadData();

    } catch (requestError) {

      setError(requestError.message);

    } finally {

      setSaving(false);

    }

  };

  // ========================================
  // DELETE RECORDS
  // ========================================

  const removeEmployee = async employee => {

    if (!window.confirm(`Delete ${employee.name}?`)) {
      return;
    }

    try {

      await deleteEmployee(employee.id);
      setNotice('Employee deleted.');
      await loadData();

    } catch (requestError) {

      setError(requestError.message);

    }

  };

  const removeAttendance = async record => {

    if (!window.confirm('Delete this attendance record?')) {
      return;
    }

    try {

      await deleteAttendance(record.id);
      setNotice('Attendance record deleted.');
      await loadData();

    } catch (requestError) {

      setError(requestError.message);

    }

  };

  // ========================================
  // NAVIGATION
  // ========================================

  const navigate = view => {

    setActiveView(view);
    setQuery('');

  };

  const pageTitle = {
    overview: 'Dashboard',
    employees: 'Employees',
    attendance: 'Attendance',
    payroll: 'Payroll',
    accounts: 'Accounts',
  }[activeView];

  // ========================================
  // MAIN UI
  // ========================================

  return (

    <div className="app-shell">

      {/* SIDEBAR */}

      <aside className="sidebar">

        <a
          className="brand"
          href="/"
          aria-label="PeopleDesk home"
        >
          <span className="brand-mark">P</span>

          <span>
            people
            <span className="brand-light">desk</span>
          </span>

        </a>

        <div className="workspace-label">
          WORKSPACE
        </div>

        <nav
          className="side-nav"
          aria-label="Main navigation"
        >

          <button
            className={
              activeView === 'overview'
                ? 'nav-item active'
                : 'nav-item'
            }
            onClick={() => navigate('overview')}
          >
            <span className="nav-icon">⌂</span>
            Overview
          </button>

          {roles.includes('ADMIN') && <button
            className={activeView === 'accounts' ? 'nav-item active' : 'nav-item'}
            onClick={() => navigate('accounts')}
          >
            <span className="nav-icon">⚙</span>
            Accounts
          </button>}

          <button
            className={
              activeView === 'employees'
                ? 'nav-item active'
                : 'nav-item'
            }
            onClick={() => navigate('employees')}
          >
            <span className="nav-icon">♙</span>
            Employees

            <span className="nav-count">
              {employees.length}
            </span>

          </button>

          <button
            className={
              activeView === 'attendance'
                ? 'nav-item active'
                : 'nav-item'
            }
            onClick={() => navigate('attendance')}
          >
            <span className="nav-icon">▦</span>
            Attendance
          </button>

          {/* NEW PAYROLL NAVIGATION */}

          <button
            className={
              activeView === 'payroll'
                ? 'nav-item active'
                : 'nav-item'
            }
            onClick={() => navigate('payroll')}
          >
            <span className="nav-icon">₹</span>
            Payroll
          </button>

        </nav>

        <div className="sidebar-footer">

          <span className="avatar avatar-small">
            {roles.includes('ADMIN') ? 'AD' : canManage ? 'HR' : 'EM'}
          </span>

          <span>
            <strong>{account?.email || 'PeopleDesk user'}</strong>
            <small>{roles.join(', ')}</small>
          </span>

          <button className="text-button" onClick={logout}>Sign out</button>
          <span className="footer-dots">
            ···
          </span>

        </div>

      </aside>

      {/* MAIN AREA */}

      <main className="main-area">

        <header className="topbar">

          <div className="breadcrumb">

            Workspace <span>/</span>

            <strong>{pageTitle}</strong>

          </div>

          <div className="topbar-actions">

            <a
              className="api-link"
              href={`${import.meta.env.VITE_API_URL || 'http://localhost:8080'}/swagger-ui/index.html`}
              target="_blank"
              rel="noreferrer"
            >
              API docs ↗
            </a>

            <span className="avatar">{roles.includes('ADMIN') ? 'AD' : canManage ? 'HR' : 'EM'}</span>

          </div>

        </header>

        <section className="content">

          {/* PAYROLL PAGE */}

          {activeView === 'payroll' ? (

            <Payroll employees={employees} roles={roles} employeeId={account?.employeeId} />

          ) : activeView === 'accounts' && roles.includes('ADMIN') ? (

            <AccountManagement demoWorkspace={account?.demoWorkspace} />

          ) : (

            <>

              {/* PAGE HEADING */}

              <div className="page-heading">

                <div>

                  <p className="eyebrow">

                    {new Date().toLocaleDateString(
                      undefined,
                      {
                        weekday: 'long',
                        month: 'long',
                        day: 'numeric'
                      }
                    )}

                  </p>

                  <h1>
                    {activeView === 'overview'
                      ? `Good day${account?.email ? `, ${account.email}` : ''}`
                      : pageTitle}
                  </h1>

                  <p className="page-subtitle">

                    {activeView === 'overview'
                      ? 'Here is what is happening across your team today.'
                      : activeView === 'employees'
                        ? 'Manage your employee directory and profile details.'
                        : 'Review and manage daily employee attendance.'}

                  </p>

                </div>

                <div className="heading-actions">

                  <button
                    className="button button-secondary"
                    onClick={loadData}
                    disabled={loading}
                  >
                    ↻ <span>Refresh</span>
                  </button>

                  {canManage && activeView !== 'attendance' && (

                    <button
                      className="button button-primary"
                      onClick={() => openEmployeeForm()}
                    >
                      ＋ <span>Add employee</span>
                    </button>

                  )}

                  {canManage && activeView === 'attendance' && (

                    <button
                      className="button button-primary"
                      onClick={() => openAttendanceForm()}
                      disabled={!employees.length}
                    >
                      ＋ <span>Record attendance</span>
                    </button>

                  )}

                </div>

              </div>

              {/* ERROR AND SUCCESS MESSAGES */}

              {error && (

                <div
                  className="alert alert-error"
                  role="alert"
                >

                  <span>
                    <strong>
                      Could not complete the request.
                    </strong>
                    {' '}{error}
                  </span>

                  <button
                    className="alert-close"
                    onClick={() => setError('')}
                    aria-label="Dismiss error"
                  >
                    ×
                  </button>

                </div>

              )}

              {notice && (

                <div
                  className="toast-message"
                  role="status"
                >
                  {notice}
                </div>

              )}

              {/* OVERVIEW PAGE */}

              {activeView === 'overview' && (

                <>

                  <div className="stats-grid">

                    <StatCard
                      label="Total employees"
                      value={totalEmployees}
                      detail="In your directory"
                      icon="♙"
                      tone="blue"
                    />

                    <StatCard
                      label="Present today"
                      value={presentToday}
                      detail={`${presentToday} present employees`}
                      icon="✓"
                      tone="green"
                    />

                    <StatCard
                      label="Not marked"
                      value={notMarked}
                      detail="Awaiting attendance"
                      icon="◷"
                      tone="amber"
                    />

                    <StatCard
                      label="Attendance rate"
                      value={`${attendanceRate}%`}
                      detail="Present employees / total employees"
                      icon="↗"
                      tone="violet"
                    />

                  </div>

                  <div className="overview-grid">

                    <section className="panel recent-panel">

                      <div className="panel-heading">

                        <div>
                          <h2>Recent attendance</h2>
                          <p>Latest records from your team</p>
                        </div>

                        <button
                          className="text-button"
                          onClick={() => navigate('attendance')}
                        >
                          View all <span>→</span>
                        </button>

                      </div>

                      <AttendanceTable
                        records={[...attendance]
                          .sort((a, b) =>
                            b.attendanceDate.localeCompare(
                              a.attendanceDate
                            )
                          )
                          .slice(0, 5)}
                        employeesById={employeesById}
                        loading={loading}
                        canManage={canManage}
                        compact
                        onEdit={openAttendanceForm}
                        onDelete={removeAttendance}
                      />

                    </section>

                    <section className="panel team-panel">

                      <div className="panel-heading">

                        <div>
                          <h2>Team snapshot</h2>
                          <p>Employee directory overview</p>
                        </div>

                        <button
                          className="text-button"
                          onClick={() => navigate('employees')}
                        >
                          Directory <span>→</span>
                        </button>

                      </div>

                      {loading ? (

                        <Loading />

                      ) : employees.length ? (

                        <div className="team-list">

                          {employees
                            .slice(0, 5)
                            .map((employee, index) => (

                              <div
                                className="team-person"
                                key={employee.id}
                              >

                                <span
                                  className={`avatar avatar-${index % 4}`}
                                >
                                  {initials(employee.name)}
                                </span>

                                <span className="team-person-name">

                                  <strong>
                                    {employee.name}
                                  </strong>

                                  <small>
                                    {employee.designation ||
                                      employee.department ||
                                      'Team member'}
                                  </small>

                                </span>

                                <span className="person-department">
                                  {employee.department || '—'}
                                </span>

                              </div>

                            ))}

                        </div>

                      ) : (

                        <EmptyState
                          title="No employees yet"
                          message="Add your first employee to get started."
                        />

                      )}

                    </section>

                  </div>

                </>

              )}

              {/* EMPLOYEES PAGE */}

              {activeView === 'employees' && (

                <section className="panel table-panel">

                  <TableToolbar
                    title="All employees"
                    count={filteredEmployees.length}
                    query={query}
                    onQuery={setQuery}
                    placeholder="Search name, email, department..."
                    action={canManage && (
                      <button
                        className="button button-primary button-small"
                        onClick={() => openEmployeeForm()}
                      >
                        ＋ Add employee
                      </button>
                    )}
                  />

                  <EmployeeTable
                    employees={filteredEmployees}
                    loading={loading}
                    canManage={canManage}
                    onEdit={openEmployeeForm}
                    onDelete={removeEmployee}
                  />

                </section>

              )}

              {/* ATTENDANCE PAGE */}

              {activeView === 'attendance' && (

                <section className="panel table-panel">

                  <TableToolbar
                    title="Attendance records"
                    count={filteredAttendance.length}
                    query={query}
                    onQuery={setQuery}
                    placeholder="Search employee, status, date..."
                    action={canManage && (
                      <button
                        className="button button-primary button-small"
                        onClick={() => openAttendanceForm()}
                        disabled={!employees.length}
                      >
                        ＋ Record attendance
                      </button>
                    )}
                  />

                  {!employees.length && !loading && (

                    <div className="inline-notice">
                      Add an employee before recording attendance.
                    </div>

                  )}

                  <AttendanceTable
                    records={filteredAttendance}
                    employeesById={employeesById}
                    loading={loading}
                    canManage={canManage}
                    onEdit={openAttendanceForm}
                    onDelete={removeAttendance}
                  />

                </section>

              )}

            </>

          )}

        </section>

      </main>

      {/* EMPLOYEE AND ATTENDANCE MODAL */}

      {dialog && (

        <div
          className="modal-backdrop"
          onMouseDown={event => {
            if (event.target === event.currentTarget) {
              closeDialog();
            }
          }}
        >

          <section
            className="modal-card"
            role="dialog"
            aria-modal="true"
            aria-labelledby="modal-title"
          >

            <div className="modal-heading">

              <div>

                <p className="eyebrow">
                  {dialog.item ? 'EDIT DETAILS' : 'NEW RECORD'}
                </p>

                <h2 id="modal-title">

                  {dialog.type === 'employee'
                    ? dialog.item
                      ? 'Update employee'
                      : 'Add employee'
                    : dialog.item
                      ? 'Update attendance'
                      : 'Record attendance'}

                </h2>

              </div>

              <button
                className="icon-button"
                onClick={closeDialog}
                aria-label="Close dialog"
              >
                ×
              </button>

            </div>

            <form onSubmit={submitDialog}>

              {dialog.type === 'employee' ? (

                <div className="form-grid">

                  <FormField
                    label="Full name"
                    name="name"
                    value={dialog.values.name}
                    onChange={updateFormValue}
                    required
                  />

                  <FormField
                    label="Email address"
                    name="email"
                    type="email"
                    value={dialog.values.email}
                    onChange={updateFormValue}
                    required
                  />

                  <FormField
                    label="Department"
                    name="department"
                    value={dialog.values.department}
                    onChange={updateFormValue}
                    placeholder="e.g. Engineering"
                  />

                  <FormField
                    label="Designation"
                    name="designation"
                    value={dialog.values.designation}
                    onChange={updateFormValue}
                    required
                    placeholder="e.g. Software Engineer"
                  />

                  <FormField
                    label="Tech stack"
                    name="techStack"
                    value={dialog.values.techStack}
                    onChange={updateFormValue}
                    required
                    placeholder="e.g. Java, React"
                  />

                  <FormField
                    label="Monthly Salary"
                    name="salary"
                    type="number"
                    min="0"
                    step="0.01"
                    value={dialog.values.salary}
                    onChange={updateFormValue}
                    required
                  />

                </div>

              ) : (

                <div className="form-grid">

                  <label className="form-field">

                    <span>Employee</span>

                    <select
                      name="employeeId"
                      value={dialog.values.employeeId}
                      onChange={updateFormValue}
                      required
                    >

                      {employees.map(employee => (

                        <option
                          value={employee.id}
                          key={employee.id}
                        >
                          {employee.name} · #{employee.id}
                        </option>

                      ))}

                    </select>

                  </label>

                  <FormField
                    label="Attendance date"
                    name="attendanceDate"
                    type="date"
                    value={dialog.values.attendanceDate}
                    onChange={updateFormValue}
                    required
                  />

                  <label className="form-field">

                    <span>Status</span>

                    <select
                      name="status"
                      value={dialog.values.status}
                      onChange={updateFormValue}
                      required
                    >
                      <option value="PRESENT">Present</option>
                      <option value="ABSENT">Absent</option>
                      <option value="LEAVE">Leave</option>
                    </select>

                  </label>

                  {dialog.values.status === 'PRESENT' && (

                    <>

                      <FormField
                        label="Check-in time"
                        name="checkInTime"
                        type="time"
                        value={dialog.values.checkInTime}
                        onChange={updateFormValue}
                      />

                      <FormField
                        label="Check-out time"
                        name="checkOutTime"
                        type="time"
                        value={dialog.values.checkOutTime}
                        onChange={updateFormValue}
                      />

                    </>

                  )}

                </div>

              )}

              <div className="modal-actions">

                <button
                  type="button"
                  className="button button-secondary"
                  onClick={closeDialog}
                  disabled={saving}
                >
                  Cancel
                </button>

                <button
                  type="submit"
                  className="button button-primary"
                  disabled={saving}
                >

                  {saving
                    ? 'Saving…'
                    : dialog.item
                      ? 'Save changes'
                      : 'Create record'}

                </button>

              </div>

            </form>

          </section>

        </div>

      )}

    </div>

  );

}

// ========================================
// STAT CARD COMPONENT
// ========================================

function StatCard({ label, value, detail, icon, tone }) {

  return (

    <article className="stat-card">

      <div className="stat-top">

        <span>{label}</span>

        <span className={`stat-icon ${tone}`}>
          {icon}
        </span>

      </div>

      <strong className="stat-value">
        {value}
      </strong>

      <span className="stat-detail">
        {detail}
      </span>

    </article>

  );

}

// ========================================
// TABLE TOOLBAR
// ========================================

function TableToolbar({
  title,
  count,
  query,
  onQuery,
  placeholder,
  action
}) {

  return (

    <div className="table-toolbar">

      <div>

        <h2>
          {title}
          {' '}
          <span className="count-pill">{count}</span>
        </h2>

        <p>Manage your HR records</p>

      </div>

      <div className="toolbar-actions">

        <label className="search-box">

          <span>⌕</span>

          <input
            value={query}
            onChange={event => onQuery(event.target.value)}
            placeholder={placeholder}
          />

        </label>

        {action}

      </div>

    </div>

  );

}

// ========================================
// EMPLOYEE TABLE
// ========================================

function EmployeeTable({
  employees,
  loading,
  canManage,
  onEdit,
  onDelete
}) {

  if (loading) return <Loading />;

  if (!employees.length) {

    return (

      <EmptyState
        title="No employees found"
        message="Add an employee or change your search."
      />

    );

  }

  return (

    <div className="table-scroll">

      <table>

        <thead>

          <tr>
            <th>EMPLOYEE</th>
            <th>DEPARTMENT</th>
            <th>DESIGNATION</th>
            <th>TECH STACK</th>
            <th>MONTHLY SALARY</th>
            {canManage && <th />}
          </tr>

        </thead>

        <tbody>

          {employees.map((employee, index) => (

            <tr key={employee.id}>

              <td>

                <div className="employee-cell">

                  <span className={`avatar avatar-${index % 4}`}>
                    {initials(employee.name)}
                  </span>

                  <span>

                    <strong>{employee.name}</strong>
                    <small>{employee.email}</small>

                  </span>

                </div>

              </td>

              <td>{employee.department || '—'}</td>

              <td>{employee.designation || '—'}</td>

              <td>

                <span className="tech-tag">
                  {employee.techStack || '—'}
                </span>

              </td>

              <td>{formatMoney(employee.salary)}</td>

              {canManage && <td>
                <RowActions
                  onEdit={() => onEdit(employee)}
                  onDelete={() => onDelete(employee)}
                />

              </td>}

            </tr>

          ))}

        </tbody>

      </table>

    </div>

  );

}

// ========================================
// ATTENDANCE TABLE
// ========================================

function AttendanceTable({
  records,
  employeesById,
  loading,
  canManage,
  onEdit,
  onDelete,
  compact = false
}) {

  if (loading) return <Loading />;

  if (!records.length) {

    return (

      <EmptyState
        title="No attendance records"
        message="Attendance entries will appear here once recorded."
      />

    );

  }

  return (

    <div className="table-scroll">

      <table>

        <thead>

          <tr>
            <th>EMPLOYEE</th>
            <th>DATE</th>
            <th>STATUS</th>
            <th>CHECK IN</th>
            <th>CHECK OUT</th>

            {!compact && canManage && <th />}

          </tr>

        </thead>

        <tbody>

          {records.map((record, index) => {

            const employee = employeesById.get(
              record.employeeId
            );

            return (

              <tr key={record.id}>

                <td>

                  <div className="employee-cell">

                    <span className={`avatar avatar-${index % 4}`}>

                      {initials(
                        employee?.name || `#${record.employeeId}`
                      )}

                    </span>

                    <span>

                      <strong>
                        {employee?.name ||
                          `Employee #${record.employeeId}`}
                      </strong>

                      <small>
                        {employee?.department || 'Team member'}
                      </small>

                    </span>

                  </div>

                </td>

                <td>{formatDate(record.attendanceDate)}</td>

                <td>

                  <StatusBadge status={record.status} />

                </td>

                <td>
                  {record.checkInTime?.slice(0, 5) || '—'}
                </td>

                <td>
                  {record.checkOutTime?.slice(0, 5) || '—'}
                </td>

                {!compact && canManage && (

                  <td>

                    <RowActions
                      onEdit={() => onEdit(record)}
                      onDelete={() => onDelete(record)}
                    />

                  </td>

                )}

              </tr>

            );

          })}

        </tbody>

      </table>

    </div>

  );

}

// ========================================
// EDIT AND DELETE BUTTONS
// ========================================

function RowActions({ onEdit, onDelete }) {

  return (

    <div className="row-actions">

      <button
        onClick={onEdit}
        aria-label="Edit record"
        title="Edit"
      >
        ✎
      </button>

      <button
        onClick={onDelete}
        aria-label="Delete record"
        title="Delete"
      >
        ×
      </button>

    </div>

  );

}

// ========================================
// ATTENDANCE STATUS BADGE
// ========================================

function StatusBadge({ status }) {

  const display = {
    PRESENT: 'Present',
    ABSENT: 'Absent',
    LEAVE: 'Leave'
  }[status] || status;

  return (

    <span className={`status-badge status-${String(status).toLowerCase()}`}>

      <i />

      {display}

    </span>

  );

}

// ========================================
// FORM FIELD
// ========================================

function FormField({ label, ...props }) {

  return (

    <label className="form-field">

      <span>{label}</span>

      <input {...props} />

    </label>

  );

}

// ========================================
// LOADING COMPONENT
// ========================================

function Loading() {

  return (

    <div className="loading-state">

      <span className="spinner" />

      Loading records…

    </div>

  );

}

// ========================================
// EMPTY STATE
// ========================================

function EmptyState({ title, message }) {

  return (

    <div className="empty-state">

      <span className="empty-icon">▤</span>

      <strong>{title}</strong>

      <p>{message}</p>

    </div>

  );

}

// ========================================
// HELPER FUNCTIONS
// ========================================

function initials(name) {

  return String(name)
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map(part => part[0].toUpperCase())
    .join('');

}

function formatDate(value) {

  if (!value) return '—';

  return new Date(`${value}T00:00:00`).toLocaleDateString(
    undefined,
    {
      month: 'short',
      day: 'numeric',
      year: 'numeric',
    }
  );

}

function formatMoney(value) {

  if (value == null || value === '') return '—';

  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(value);

}

export default Dashboard;
