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

function ex(name, muscle, sets, reps) {
  return { id: uid(), name, muscle, sets, reps };
}

// Rutina PPL de 5 días (empuje/tracción/pierna) que el usuario ya usa. La
// puede editar o borrar por completo desde la pestaña "Rutina".
function seedRoutine() {
  const r = defaultRoutine();
  r.mon = {
    title: 'Empuje',
    rest: false,
    exercises: [
      ex('Press banca con barra', 'Pecho medio', 4, '4-6'),
      ex('Press inclinado en multipower', 'Pecho superior', 3, '8-10'),
      ex('Contractor de pecho en máquina', 'Pecho interior', 3, '10-12'),
      ex('Press militar con mancuernas', 'Hombro anterior', 4, '6-8'),
      ex('Elevaciones laterales en polea unilateral', 'Hombro lateral', 3, '12-15'),
      ex('Extensiones de tríceps en polea alta con cuerda', 'Tríceps cabeza lateral', 3, '10-12'),
      ex('Catana de tríceps en polea (hacia delante)', 'Tríceps cabeza larga', 3, '10-12'),
    ],
  };
  r.tue = {
    title: 'Tracción',
    rest: false,
    exercises: [
      ex('Jalón al pecho en máquina agarre abierto', 'Dorsal · anchura', 4, '6-8'),
      ex('Remo en máquina agarre abierto', 'Trapecio · romboides · grosor', 3, '8-10'),
      ex('Pullover en polea alta con barra larga', 'Dorsal en estiramiento', 3, '10-12'),
      ex('Face pull en polea alta con cuerda', 'Hombro posterior', 3, '12-15'),
      ex('Curl de bíceps con barra Z', 'Bíceps rango medio', 4, '6-8'),
      ex('Curl de bíceps en banco inclinado máquina', 'Bíceps en estiramiento', 3, '12-15'),
      ex('Curl martillo en polea baja con cuerda', 'Braquial · braquiorradial', 3, '10-12'),
    ],
  };
  r.wed = {
    title: 'Piernas',
    rest: false,
    exercises: [
      ex('Prensa de piernas', 'Cuádriceps', 4, '6-8'),
      ex('Extensiones de cuádriceps en máquina', 'Cuádriceps aislamiento', 3, '10-12'),
      ex('Peso muerto rumano con barra', 'Isquios · Glúteo', 3, '8-10'),
      ex('Curl femoral en máquina sentado', 'Isquios aislamiento', 3, '12-15'),
      ex('Hip thrust con barra', 'Glúteo máximo', 3, '10-12'),
      ex('Gemelos en máquina de pie', 'Gemelo · sóleo', 4, '12-15'),
      ex('Elevaciones laterales con mancuernas', 'Hombro lateral', 3, '12-15'),
    ],
  };
  r.thu = {
    title: 'Empuje',
    rest: false,
    exercises: [
      ex('Press plano con mancuernas', 'Pecho medio', 3, '8-10'),
      ex('Press inclinado con mancuernas', 'Pecho superior', 3, '8-10'),
      ex('Aperturas en polea alta', 'Pecho inferior', 3, '10-12'),
      ex('Press de hombros en máquina', 'Hombro anterior', 3, '8-10'),
      ex('Elevaciones laterales en máquina', 'Hombro lateral', 3, '12-15'),
      ex('Extensiones de tríceps en polea alta con cuerda', 'Tríceps cabeza lateral', 3, '10-12'),
      ex('Press de tríceps en máquina', 'Tríceps global', 3, '12-15'),
    ],
  };
  r.fri = {
    title: 'Tracción',
    rest: false,
    exercises: [
      ex('Jalón al pecho agarre cerrado neutro', 'Dorsal bajo · redondo mayor', 4, '6-8'),
      ex('Remo en máquina agarre cerrado', 'Dorsal · grosor', 3, '8-10'),
      ex('Jalón al pecho agarre supino', 'Dorsal · espalda alta', 3, '10-12'),
      ex('Deltoides posterior en máquina (Pec Deck)', 'Hombro posterior', 3, '12-15'),
      ex('Bíceps predicador en máquina', 'Bíceps contracción máxima', 3, '6-8'),
      ex('Curl de bíceps en polea baja con barra', 'Bíceps tensión constante', 3, '10-12'),
      ex('Curl martillo con mancuernas', 'Braquial · braquiorradial', 3, '10-12'),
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

export function sessionHasData(session) {
  return session.entries.some((e) => e.sets.some((set) => set.weight !== '' || set.reps !== ''));
}

// Fechas (ISO) que tienen al menos una serie registrada. Lo usa el calendario
// para marcar los días con entrenamiento.
export function getLoggedDates() {
  return new Set(getSessions().filter(sessionHasData).map((s) => s.date));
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
