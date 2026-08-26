import { DAY_KEYS, uid } from './utils.js';

const ROUTINE_KEY = 'rutina-tracker:routine:v1';
const SESSIONS_KEY = 'rutina-tracker:sessions:v1';

function defaultRoutine() {
  const routine = {};
  for (const key of DAY_KEYS) {
    routine[key] = { title: '', rest: true, exercises: [] };
  }
  return routine;
}

// Rutina de ejemplo para que la app no arranque vacía. El usuario la puede
// editar o borrar por completo desde la pestaña "Rutina".
function seedRoutine() {
  const r = defaultRoutine();
  r.mon = {
    title: 'Empuje (pecho, hombro, tríceps)',
    rest: false,
    exercises: [
      { id: uid(), name: 'Press banca', sets: 4, reps: '8-10' },
      { id: uid(), name: 'Press militar', sets: 3, reps: '8-10' },
      { id: uid(), name: 'Fondos en paralelas', sets: 3, reps: '10-12' },
      { id: uid(), name: 'Extensión de tríceps en polea', sets: 3, reps: '12-15' },
    ],
  };
  r.tue = {
    title: 'Tirón (espalda, bíceps)',
    rest: false,
    exercises: [
      { id: uid(), name: 'Dominadas', sets: 4, reps: '6-10' },
      { id: uid(), name: 'Remo con barra', sets: 4, reps: '8-10' },
      { id: uid(), name: 'Jalón al pecho', sets: 3, reps: '10-12' },
      { id: uid(), name: 'Curl de bíceps con barra', sets: 3, reps: '10-12' },
    ],
  };
  r.wed = { title: 'Descanso', rest: true, exercises: [] };
  r.thu = {
    title: 'Pierna',
    rest: false,
    exercises: [
      { id: uid(), name: 'Sentadilla', sets: 4, reps: '6-10' },
      { id: uid(), name: 'Prensa de piernas', sets: 3, reps: '10-12' },
      { id: uid(), name: 'Peso muerto rumano', sets: 3, reps: '8-10' },
      { id: uid(), name: 'Elevación de gemelos', sets: 4, reps: '12-15' },
    ],
  };
  r.fri = {
    title: 'Hombro y core',
    rest: false,
    exercises: [
      { id: uid(), name: 'Press militar con mancuernas', sets: 4, reps: '8-10' },
      { id: uid(), name: 'Elevaciones laterales', sets: 3, reps: '12-15' },
      { id: uid(), name: 'Face pull', sets: 3, reps: '12-15' },
      { id: uid(), name: 'Plancha', sets: 3, reps: '30-45 seg' },
    ],
  };
  r.sat = { title: 'Descanso', rest: true, exercises: [] };
  r.sun = { title: 'Descanso', rest: true, exercises: [] };
  return r;
}

export function getRoutine() {
  const raw = localStorage.getItem(ROUTINE_KEY);
  if (!raw) {
    // Persist the seed immediately so exercise IDs stay stable across reloads
    // (sessions logged today reference these IDs).
    const seeded = seedRoutine();
    saveRoutine(seeded);
    return seeded;
  }
  try {
    const parsed = JSON.parse(raw);
    return { ...defaultRoutine(), ...parsed };
  } catch {
    return defaultRoutine();
  }
}

export function saveRoutine(routine) {
  localStorage.setItem(ROUTINE_KEY, JSON.stringify(routine));
}

export function hasStoredRoutine() {
  return localStorage.getItem(ROUTINE_KEY) !== null;
}

export function getSessions() {
  const raw = localStorage.getItem(SESSIONS_KEY);
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

export function saveSessions(sessions) {
  localStorage.setItem(SESSIONS_KEY, JSON.stringify(sessions));
}

export function getSessionByDate(date) {
  return getSessions().find((s) => s.date === date) || null;
}

export function upsertSession(session) {
  const sessions = getSessions();
  const idx = sessions.findIndex((s) => s.date === session.date);
  if (idx >= 0) sessions[idx] = session;
  else sessions.push(session);
  saveSessions(sessions);
}

export function deleteSession(date) {
  saveSessions(getSessions().filter((s) => s.date !== date));
}

// Última sesión registrada para ese día de la semana, anterior a la fecha dada.
// Es la referencia que se muestra para "la semana pasada hice esto".
export function getLastSessionForDayKey(dayKey, beforeDate) {
  const sessions = getSessions()
    .filter((s) => s.dayKey === dayKey && s.date < beforeDate)
    .sort((a, b) => (a.date < b.date ? 1 : -1));
  return sessions[0] || null;
}

export function exportData() {
  return JSON.stringify(
    { routine: getRoutine(), sessions: getSessions(), exportedAt: new Date().toISOString() },
    null,
    2
  );
}

export function importData(jsonStr) {
  const data = JSON.parse(jsonStr);
  if (data.routine) saveRoutine({ ...defaultRoutine(), ...data.routine });
  if (Array.isArray(data.sessions)) saveSessions(data.sessions);
}

export function resetAllData() {
  localStorage.removeItem(ROUTINE_KEY);
  localStorage.removeItem(SESSIONS_KEY);
}
