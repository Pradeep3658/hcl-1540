import { afterEach, describe, expect, it, vi } from 'vitest';
vi.mock('./auth.js', () => ({
  authManager: {
    getUser: vi.fn().mockResolvedValue({ access_token: 'test-access-token', expired: false }),
  },
}));
import { createAttendance, getEmployees } from './api.js';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('HRMS API client', () => {
  it('loads employee rows from the backend list endpoint', async () => {
    const employees = [{ id: 7, name: 'Jordan Lee' }];
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify(employees), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );
    vi.stubGlobal('fetch', fetchMock);

    await expect(getEmployees()).resolves.toEqual(employees);
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/employees$/);
  });

  it('sends an attendance create payload as JSON', async () => {
    const record = {
      employeeId: 7,
      attendanceDate: '2026-12-03',
      status: 'PRESENT',
      checkInTime: null,
      checkOutTime: null,
    };
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ id: 12, ...record }), {
        status: 201,
        headers: { 'Content-Type': 'application/json' },
      }),
    );
    vi.stubGlobal('fetch', fetchMock);

    await createAttendance(record);
    expect(fetchMock).toHaveBeenCalledWith(
      expect.stringMatching(/\/attendance$/),
      expect.objectContaining({
        method: 'POST',
        headers: { Authorization: 'Bearer test-access-token', 'Content-Type': 'application/json' },
        body: JSON.stringify(record),
      }),
    );
  });

  it('surfaces Spring problem details from failed API responses', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ detail: 'Attendance already exists' }), {
        status: 409,
        headers: { 'Content-Type': 'application/problem+json' },
      }),
    );
    vi.stubGlobal('fetch', fetchMock);

    await expect(createAttendance({})).rejects.toThrow('Attendance already exists');
  });
});
