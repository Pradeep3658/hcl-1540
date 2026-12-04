import { afterEach, describe, expect, it, vi } from 'vitest';
import { getAttendanceStats, getLocalDateString, validateAttendanceTimes } from './attendanceStats.js';

describe('getAttendanceStats', () => {
  it('counts PRESENT and ABSENT as marked and calculates rate over distinct employees', () => {
    expect(getAttendanceStats([{ id: 1 }, { id: 2 }], [
      { employeeId: 1, attendanceDate: '2026-12-05', status: 'PRESENT' },
      { employeeId: 2, attendanceDate: '2026-12-05', status: 'ABSENT' },
    ], '2026-12-05')).toEqual({ totalEmployees: 2, presentToday: 1, notMarked: 0, attendanceRate: 50 });
  });

  it('counts LEAVE as marked and ignores duplicates, invalid statuses, unknown employees, and future records', () => {
    const rows = [
      { employeeId: 1, attendanceDate: '2026-12-05', status: 'PRESENT' },
      { employeeId: '1', attendanceDate: '2026-12-05', status: 'PRESENT' },
      { employeeId: 2, attendanceDate: '2026-12-05', status: 'LEAVE' },
      { employeeId: 2, attendanceDate: '2026-12-05', status: 'UNKNOWN' },
      { employeeId: 1, attendanceDate: '2026-12-06', status: 'PRESENT' },
      { employeeId: 3, attendanceDate: '2026-12-05', status: 'PRESENT' },
    ];
    expect(getAttendanceStats([{ id: 1 }, { id: 2 }], rows, '2026-12-05'))
      .toEqual({ totalEmployees: 2, presentToday: 1, notMarked: 0, attendanceRate: 50 });
    expect(getAttendanceStats([], rows, '2026-12-05'))
      .toEqual({ totalEmployees: 0, presentToday: 0, notMarked: 0, attendanceRate: 0 });
    expect(getAttendanceStats([{ id: 1 }, { id: 2 }], [], '2026-12-05').notMarked).toBe(2);
  });
});

describe('local date and attendance time validation', () => {
  it('uses local calendar date fields', () => {
    vi.stubEnv('TZ', 'Asia/Kolkata');
    expect(getLocalDateString(new Date('2026-12-04T18:45:00.000Z'))).toBe('2026-12-05');
  });
  it('rejects invalid same-day time ranges and permits equal times', () => {
    expect(validateAttendanceTimes({ status: 'PRESENT', checkInTime: '09:00', checkOutTime: '06:00' })).toContain('at or after');
    expect(validateAttendanceTimes({ status: 'PRESENT', checkInTime: '', checkOutTime: '10:00' })).toContain('check-in');
    expect(validateAttendanceTimes({ status: 'PRESENT', checkInTime: '09:00', checkOutTime: '09:00' })).toBe('');
    expect(validateAttendanceTimes({ status: 'ABSENT', checkInTime: '', checkOutTime: '' })).toBe('');
    expect(validateAttendanceTimes({ status: 'LEAVE', checkInTime: '', checkOutTime: '' })).toBe('');
    expect(validateAttendanceTimes({ status: 'ABSENT', checkInTime: '09:00', checkOutTime: '' })).toBe('');
    expect(validateAttendanceTimes({ status: 'LEAVE', checkInTime: '', checkOutTime: '10:00' })).toBe('');
  });
});

afterEach(() => vi.unstubAllEnvs());
