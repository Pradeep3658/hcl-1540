export const getLocalDateString = (date = new Date()) => {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
};

const validStatuses = new Set(['PRESENT', 'ABSENT', 'LEAVE']);

export const getAttendanceStats = (employees = [], attendance = [], date = getLocalDateString()) => {
  const employeeIds = new Set(employees.map(employee => employee.id)
    .filter(id => id !== null && id !== undefined).map(String));
  const presentIds = new Set();
  const markedIds = new Set();

  for (const record of attendance) {
    const id = record.employeeId;
    if (record.attendanceDate !== date || id === null || id === undefined
      || !employeeIds.has(String(id)) || !validStatuses.has(record.status)) continue;
    markedIds.add(String(id));
    if (record.status === 'PRESENT') presentIds.add(String(id));
  }

  const totalEmployees = employeeIds.size;
  const presentToday = presentIds.size;
  return {
    totalEmployees,
    presentToday,
    notMarked: totalEmployees - markedIds.size,
    attendanceRate: totalEmployees === 0 ? 0 : Math.round(presentToday / totalEmployees * 100),
  };
};

export const validateAttendanceTimes = ({ status, checkInTime, checkOutTime }) => {
  if (status !== 'PRESENT') return '';
  if (checkOutTime && !checkInTime) return 'Enter a check-in time before adding a check-out time.';
  if (checkInTime && checkOutTime && checkOutTime < checkInTime) {
    return 'Check-out time must be at or after check-in for same-day attendance.';
  }
  return '';
};
