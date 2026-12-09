// Demo data for the store screenshots: 4-day plan, 12 weeks (one missed), this week 2 of 4 done.
const ex = (id, name, sets, reps, base, inc, extra = {}) => ({ id, name, targetSets: sets, targetReps: reps, note: '', base, inc, ...extra });
const days = [
  { id: 'ua', name: 'Upper A', ex: [ex('bp', 'Bench press', 3, '6-8', 73.75, 1.25), ex('br', 'Barbell row', 3, '8', 60, 1.25), ex('ohp', 'Overhead press', 3, '8', 40, 0.625), ex('pu', 'Pull-up', 3, 'max', 0, 0, { bodyweight: true })] },
  { id: 'la', name: 'Lower A', ex: [ex('sq', 'Squat', 3, '5', 95, 2.5), ex('rdl', 'Romanian deadlift', 3, '8', 80, 2.5), ex('lp', 'Leg press', 3, '10', 150, 5), ex('cr', 'Calf raise', 3, '12', 60, 2.5)] },
  { id: 'ub', name: 'Upper B', ex: [ex('idp', 'Incline dumbbell press', 3, '10', 22, 0.8), ex('lpd', 'Lat pulldown', 3, '10', 55, 1.25), ex('scr', 'Seated cable row', 3, '10', 55, 1.25), ex('lr', 'Lateral raise', 3, '12', 8, 0.25)] },
  { id: 'lb', name: 'Lower B', ex: [ex('dl', 'Deadlift', 3, '5', 120, 2.5), ex('bss', 'Bulgarian split squat', 3, '8', 20, 1), ex('lc', 'Leg curl', 3, '10', 40, 1.25), ex('ht', 'Hip thrust', 3, '10', 80, 2.5)] },
];
const MON = Date.UTC(2026, 11, 7); // Monday of week 50, "this week"
const WEEK = 7 * 864e5;
function isoWeek(t) {
  const d = new Date(t); d.setUTCDate(d.getUTCDate() + 3 - ((d.getUTCDay() + 6) % 7));
  const y = d.getUTCFullYear(); const w = 1 + Math.floor((d - Date.UTC(y, 0, 1)) / WEEK);
  return `${y}-W${String(w).padStart(2, '0')}`;
}
const round = (x, step) => Math.round(x / step) * step;
module.exports = function seed(theme) {
  const sessions = {};
  for (let back = 11; back >= 0; back--) {
    if (back === 6) continue; // a missed week, so the streak is 6
    const i = 11 - back; const t = MON - back * WEEK; const wk = isoWeek(t);
    days.forEach((day, di) => {
      if (back === 0 && di >= 2) return; // this week: Upper A and Lower A done
      if (back === 9 && di === 3) return; // one short week
      const entries = {};
      for (const e of day.ex) {
        if (e.bodyweight) { const r = 6 + Math.floor(i / 2); entries[e.id] = [{ weight: null, reps: r }, { weight: null, reps: r - 1 }, { weight: null, reps: r - 2 }]; continue; }
        const ii = ['bp', 'sq', 'lp', 'dl'].includes(e.id) ? i : Math.min(i, 8);
        let w = round(e.base + e.inc * ii, e.base < 30 ? 0.5 : 1.25);
        if (e.id === 'idp') w = i >= 8 ? 30 : round(24 + i * 0.75, 2);
        const top = parseInt(e.targetReps.split('-').pop(), 10);
        let reps = [top, top, top - 1];
        if (e.id === 'bp') reps = [8, 8, 7];
        if (e.id === 'idp' && back === 1) reps = [11, 9, 8];
        entries[e.id] = reps.map((r) => ({ weight: w, reps: r }));
      }
      sessions[`${wk}|${day.id}`] = { weekKey: wk, dayId: day.id, updatedAt: new Date(t + [0, 1, 3, 4][di] * 864e5 + 18 * 36e5).toISOString(), entries };
    });
  }
  const bodyWeights = [];
  for (let back = 11; back >= 0; back--) bodyWeights.push({ date: new Date(MON - back * WEEK).toISOString().slice(0, 10), kg: round(80 - (11 - back) * 0.15, 0.1) });
  return {
    version: 1,
    plan: { days: days.map((d) => ({ id: d.id, name: d.name, exercises: d.ex.map(({ base, inc, ...e }) => e) })) },
    sessions, archived: [], bodyWeights,
    settings: { unit: 'kg', theme, restSeconds: 90, restSound: true },
  };
};
