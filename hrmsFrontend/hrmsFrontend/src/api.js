
import { authManager } from './auth.js';

const API_BASE_URL =
  (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/+$/, '');

// ==============================
// COMMON API REQUEST
// ==============================

async function request(path, options = {}) {
  let response;
  const session = await authManager.getUser();
  if (!session || session.expired) {
    window.dispatchEvent(new Event('auth-expired'));
    throw new Error('Your session expired. Please sign in again.');
  }

  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers: {
        Authorization: `Bearer ${session.access_token}`,
        ...(options.body
          ? { 'Content-Type': 'application/json' }
          : {}),
        ...options.headers,
      },
    });
  } catch {
    throw new Error(
      `Could not connect to the backend at ${API_BASE_URL}.`
    );
  }

  const contentType =
    response.headers.get('content-type') || '';

  const isJson =
    contentType.includes('application/json') ||
    contentType.includes('+json');

  const body =
    response.status === 204
      ? null
      : isJson
        ? await response.json()
        : await response.text();

  if (!response.ok) {
    if (response.status === 401) window.dispatchEvent(new Event('auth-expired'));
    const message =
      typeof body === 'string'
        ? body
        : body?.detail ||
          body?.message ||
          body?.title ||
          `Request failed (${response.status})`;

    throw new Error(message);
  }

  return body;
}

// ==============================
// EMPLOYEE SERVICE APIs
// ==============================

export const getEmployees = () =>
  request('/attendance/employees');

export const getMyEmployee = () => request('/attendance/employees/me');

export const createEmployee = (employee) =>
  request('/attendance/addEmp', {
    method: 'POST',
    body: JSON.stringify(employee),
  });

export const updateEmployee = (id, employee) =>
  request(`/attendance/updateEmp/${id}`, {
    method: 'PUT',
    body: JSON.stringify(employee),
  });

export const deleteEmployee = (id) =>
  request(`/attendance/deleteEmp/${id}`, {
    method: 'DELETE',
  });

// ==============================
// ATTENDANCE SERVICE APIs
// ==============================

export const getAttendance = () =>
  request('/attendance/attendance');

export const getEmployeeAttendance = (employeeId) =>
  request(`/attendance/attendance/employee/${employeeId}`);

export const createAttendance = (record) =>
  request('/attendance/attendance', {
    method: 'POST',
    body: JSON.stringify(record),
  });

export const updateAttendance = (id, record) =>
  request(`/attendance/attendance/${id}`, {
    method: 'PUT',
    body: JSON.stringify(record),
  });

export const deleteAttendance = (id) =>
  request(`/attendance/attendance/${id}`, {
    method: 'DELETE',
  });

// ==============================
// PAYROLL SERVICE APIs
// ==============================

export const getPayrolls = () =>
  request('/payroll/api/payroll');

export const getMyPayroll = (employeeId) => request(`/payroll/api/payroll/employee/${employeeId}`);

export const getPayrollById = (id) =>
  request(`/payroll/api/payroll/${id}`);

export const getEmployeePayroll = (employeeId) =>
  request(`/payroll/api/payroll/employee/${employeeId}`);

export const getMonthlyPayroll = (month, year) =>
  request(`/payroll/api/payroll/monthly?month=${month}&year=${year}`);

export const createPayroll = (payroll) =>
  request('/payroll/api/payroll', {
    method: 'POST',
    body: JSON.stringify(payroll),
  });

export const deletePayroll = (id) =>
  request(`/payroll/api/payroll/${id}`, {
    method: 'DELETE',
  });
