export const HOUR_OPTIONS_24 = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0'));
export const TASK_HOUR_OPTIONS = Array.from({ length: 25 }, (_, i) => i);
export const MINUTE_STEP_10_OPTIONS = [0, 10, 20, 30, 40, 50];
export const MINUTE_STEP_10_STRINGS = ['00', '10', '20', '30', '40', '50'];

const JP_WEEKDAYS = ['日', '月', '火', '水', '木', '金', '土'];

export interface ShiftCalculation {
  shiftMinutes: number;
  effectiveBreakMinutes: number;
  actualMinutes: number;
  regularMinutes: number;
  overtimeMinutes: number;
  isOvernight: boolean;
}

export function calculateShift(
  checkInHour: string,
  checkInMinute: string,
  checkOutHour: string,
  checkOutMinute: string,
  breakMinutes: number | string | null,
): ShiftCalculation {
  const inMin = Number(checkInHour) * 60 + Number(checkInMinute);
  const outMin = Number(checkOutHour) * 60 + Number(checkOutMinute);
  const isOvernight = outMin <= inMin;
  const adjustedOutMin = isOvernight ? outMin + 1440 : outMin;
  const shiftMinutes = adjustedOutMin - inMin;

  const parsedBreak =
    breakMinutes === '' || breakMinutes === null || breakMinutes === undefined
      ? NaN
      : Number(breakMinutes);
  const effectiveBreakMinutes = Number.isFinite(parsedBreak) ? Math.max(0, parsedBreak) : 0;

  const rawActual = shiftMinutes - effectiveBreakMinutes;
  const actualMinutes = Math.max(0, rawActual);
  const regularMinutes = Math.min(actualMinutes, 480);
  const overtimeMinutes = Math.max(actualMinutes - 480, 0);

  return {
    shiftMinutes,
    effectiveBreakMinutes,
    actualMinutes,
    regularMinutes,
    overtimeMinutes,
    isOvernight,
  };
}

export function formatMinutesToHours(minutes: number): string {
  const safe = Math.max(0, Math.floor(minutes));
  const h = Math.floor(safe / 60);
  const m = safe % 60;
  return `${h}:${String(m).padStart(2, '0')}`;
}

export function splitTimeString(time: string | null | undefined, fallbackHour = '08', fallbackMin = '00'): {
  hour: string;
  minute: string;
} {
  if (!time || !time.includes(':')) {
    return { hour: fallbackHour, minute: fallbackMin };
  }
  const [h, m] = time.split(':');
  return {
    hour: String(Number(h) || 0).padStart(2, '0'),
    minute: String(Number(m) || 0).padStart(2, '0'),
  };
}

export function toLocalDateString(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getTodayDateString(): string {
  return toLocalDateString(new Date());
}

export function formatDateJpLong(isoDate: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate);
  if (!match) return isoDate;
  const [, y, m, d] = match;
  const dt = new Date(Number(y), Number(m) - 1, Number(d));
  const wd = JP_WEEKDAYS[dt.getDay()];
  return `${y}年${m}月${d}日 (${wd})`;
}

export function formatDateSlashJp(isoDate: string): string {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate);
  if (!match) return isoDate;
  const [, y, m, d] = match;
  const dt = new Date(Number(y), Number(m) - 1, Number(d));
  const wd = JP_WEEKDAYS[dt.getDay()];
  return `${y}/${m}/${d} (${wd})`;
}

/**
 * BR-14: Month M is locked after 23:59:59 on day 01 of month M+1.
 */
export function isDateLocked(isoDate: string, now: Date = new Date()): boolean {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate);
  if (!match) return true;
  const year = Number(match[1]);
  const month = Number(match[2]); // 1..12
  // Day 1 of month M+1 at 23:59:59.999 local time
  const deadline = new Date(year, month, 1, 23, 59, 59, 999);
  return now.getTime() > deadline.getTime();
}

export function isFutureDate(isoDate: string, now: Date = new Date()): boolean {
  return isoDate > toLocalDateString(now);
}
