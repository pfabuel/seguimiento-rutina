import {
  getRoutine,
  getSessionByDate,
  getLastSessionForDayKey,
  upsertSession,
  deleteSession,
} from './storage.js';
import { DAY_LABELS, dayKeyFromDate, formatDateISO, formatDateHuman, escapeHtml } from './utils.js';

let saveTimer = null;
let currentSession = null;
let flashTimer = null;

export function renderToday(container) {
  const today = new Date();
  const dateStr = formatDateISO(today);
  const dayKey = dayKeyFromDate(today);
  const routine = getRoutine();
  const dayPlan = routine[dayKey];

  const existing = getSessionByDate(dateStr);
  const lastSession = getLastSessionForDayKey(dayKey, dateStr);

  currentSession = existing || {
    id: dateStr,
    date: dateStr,
    dayKey,
    entries: [],
  };

  if (!dayPlan || dayPlan.rest || dayPlan.exercises.length === 0) {
    container.innerHTML = `
      <div class="today-header">
        <h2>${formatDateHuman(dateStr)}</h2>
      </div>
      <div class="rest-card">
        <p class="rest-emoji">💤</p>
        <p>${dayPlan && dayPlan.rest ? 'Hoy toca descanso.' : 'No hay ejercicios configurados para hoy.'}</p>
        <p class="rest-hint">Puedes editar los días de tu rutina en la pestaña "Rutina".</p>
      </div>
    `;
    return;
  }

  const entriesByExerciseId = new Map(currentSession.entries.map((e) => [e.exerciseId, e]));
  const lastEntriesByExerciseId = new Map(
    (lastSession ? lastSession.entries : []).map((e) => [e.exerciseId, e])
  );

  const cardsHtml = dayPlan.exercises
    .map((ex) => {
      const entry = entriesByExerciseId.get(ex.id);
      const lastEntry = lastEntriesByExerciseId.get(ex.id);
      const rows = [];
      for (let i = 0; i < ex.sets; i++) {
        const savedSet = entry && entry.sets[i];
        const lastSet = lastEntry && lastEntry.sets[i];
        const weightVal = savedSet ? savedSet.weight : '';
        const repsVal = savedSet ? savedSet.reps : '';
        const refText = lastSet && (lastSet.weight !== '' || lastSet.reps !== '')
          ? `Última vez: ${lastSet.weight || '–'} kg × ${lastSet.reps || '–'}`
          : 'Sin referencia previa';
        rows.push(`
          <div class="set-row" data-exercise="${ex.id}" data-set="${i}">
            <span class="set-num">${i + 1}</span>
            <input
              type="number"
              inputmode="decimal"
              class="input-weight"
              placeholder="${lastSet && lastSet.weight !== '' ? lastSet.weight : 'kg'}"
              value="${weightVal}"
              step="0.5"
              min="0"
            />
            <span class="set-x">×</span>
            <input
              type="number"
              inputmode="numeric"
              class="input-reps"
              placeholder="${lastSet && lastSet.reps !== '' ? lastSet.reps : 'reps'}"
              value="${repsVal}"
              min="0"
            />
            <span class="set-ref">${refText}</span>
          </div>
        `);
      }
      return `
        <div class="exercise-card">
          <div class="exercise-head">
            <h3>${escapeHtml(ex.name)}</h3>
            <span class="exercise-target">${ex.sets} series · ${escapeHtml(ex.reps)} reps</span>
          </div>
          <div class="sets-list">${rows.join('')}</div>
        </div>
      `;
    })
    .join('');

  container.innerHTML = `
    <div class="today-header">
      <h2>${formatDateHuman(dateStr)}</h2>
      ${dayPlan.title ? `<p class="today-subtitle">${escapeHtml(dayPlan.title)}</p>` : ''}
      <span class="save-indicator" id="save-indicator"></span>
    </div>
    <div id="exercise-cards">${cardsHtml}</div>
    <button type="button" class="btn-secondary" id="clear-day-btn">Vaciar el registro de hoy</button>
  `;

  container.querySelectorAll('.set-row input').forEach((input) => {
    input.addEventListener('input', onInputChange);
  });

  const clearBtn = container.querySelector('#clear-day-btn');
  clearBtn.addEventListener('click', () => {
    if (!confirm('¿Vaciar todo lo registrado hoy?')) return;
    deleteSession(dateStr);
    renderToday(container);
  });

  buildEntriesFromDom(dayPlan);
}

function buildEntriesFromDom(dayPlan) {
  currentSession.entries = dayPlan.exercises.map((ex) => {
    const sets = [];
    for (let i = 0; i < ex.sets; i++) {
      const row = document.querySelector(`.set-row[data-exercise="${ex.id}"][data-set="${i}"]`);
      const weight = row ? row.querySelector('.input-weight').value : '';
      const reps = row ? row.querySelector('.input-reps').value : '';
      sets.push({ weight, reps });
    }
    return { exerciseId: ex.id, exerciseName: ex.name, sets };
  });
}

function onInputChange(e) {
  const row = e.target.closest('.set-row');
  const exerciseId = row.dataset.exercise;
  const setIdx = Number(row.dataset.set);
  const weight = row.querySelector('.input-weight').value;
  const reps = row.querySelector('.input-reps').value;

  let entry = currentSession.entries.find((en) => en.exerciseId === exerciseId);
  if (!entry) {
    entry = { exerciseId, exerciseName: '', sets: [] };
    currentSession.entries.push(entry);
  }
  entry.sets[setIdx] = { weight, reps };

  scheduleSave();
}

function scheduleSave() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    upsertSession(currentSession);
    flashSaved();
  }, 400);
}

function flashSaved() {
  const indicator = document.getElementById('save-indicator');
  if (!indicator) return;
  indicator.textContent = 'Guardado ✓';
  indicator.classList.add('visible');
  clearTimeout(flashTimer);
  flashTimer = setTimeout(() => indicator.classList.remove('visible'), 1500);
}
