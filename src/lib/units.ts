import type { Unit } from './types';

export const LB_PER_KG = 2.2046226218;

export function toDisplay(kg: number, unit: Unit): number {
  return unit === 'kg' ? kg : kg * LB_PER_KG;
}

export function fromDisplay(value: number, unit: Unit): number {
  return unit === 'kg' ? value : value / LB_PER_KG;
}

/** "82.5", "100", "135" – at most two decimals, no trailing zeros. */
export function formatWeight(kg: number, unit: Unit, decimals = 2): string {
  const v = toDisplay(kg, unit);
  const factor = 10 ** decimals;
  return String(Math.round(v * factor) / factor);
}

/** A change in weight with its sign and one decimal: "+0.8", "−1.2" (a real minus sign) or "0". */
export function formatSignedWeight(kg: number, unit: Unit): string {
  const value = Math.round(toDisplay(kg, unit) * 10) / 10;
  return `${value > 0 ? '+' : value < 0 ? '−' : ''}${Math.abs(value)}`;
}

const whole = new Intl.NumberFormat('en-GB', { maximumFractionDigits: 0 });
const oneDecimal = new Intl.NumberFormat('en-GB', { maximumFractionDigits: 1 });

export function formatInt(n: number): string {
  return whole.format(n);
}

/** 1,284 / 12.9K / 4.2M */
export function formatCompact(n: number): string {
  const abs = Math.abs(n);
  if (abs >= 1_000_000) return `${oneDecimal.format(n / 1_000_000)}M`;
  if (abs >= 10_000) return `${oneDecimal.format(n / 1000)}K`;
  return whole.format(n);
}

export function formatPct(pct: number): string {
  const abs = Math.abs(pct);
  const text = abs >= 10 ? Math.round(abs).toString() : oneDecimal.format(abs);
  return `${text}%`;
}

/** Accepts "82.5" and "82,5". Returns null for empty or invalid input. */
export function parseNumber(text: string): number | null {
  const cleaned = text.trim().replace(',', '.');
  if (cleaned === '') return null;
  const n = Number(cleaned);
  return Number.isFinite(n) && n >= 0 ? n : null;
}
