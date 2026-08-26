import {
  getRoutine,
  getSessionByDate,
  getLastSessionForDayKey,
  upsertSession,
  deleteSession,
} from './storage.js';
import { dayKeyFromDate, formatDateISO, formatDateHuman, parseDateISO, escapeHtml } from './utils.js';
import { bindCalendar } from './calendar.js';
import { renderExerciseChart } from './chart.js';

let saveTimer = null;
let currentSession = null;
let flashTimer = null;

let selectedDate = null; // ISO string, la fecha que se está viendo/editando
let calendarOpen = false;
let calendarViewDate = null; // Date, primer día del mes mostrado en el calendario

// currentSession ya se mantiene al día en cada pulsación (ver onInputChange);
// esto solo adelanta la escritura a localStorage que el debounce retrasaba,
// para no perder la última pulsación al cambiar de fecha o de pestaña.
export function flushPendingToday() {
  if (saveTimer) {
    clearTimeout(saveTimer);
    saveTimer = null;
    if (currentSession) upsertSession(currentSession);
  }
}

export function renderToday(container) {
  if (!selectedDate) selectedDate = formatDateISO(new Date());
  if (!calendarViewDate) calendarViewDate = startOfMonth(parseDateISO(selectedDate));

  const todayISO = formatDateISO(new Date());
  const dayKey = dayKeyFromDate(parseDateISO(selectedDate));
  const routine = getRoutine();
  const dayPlan = routine[dayKey];

  const existing = getSessionByDate(selectedDate);
  const lastSession = getLastSessionForDayKey(dayKey, selectedDate);

  currentSession = existing || {
    id: selectedDate,
    date: selectedDate,
    dayKey,
    entries: [],
  };

  const topBarHtml = `
    <div class="date-bar">
      <input type="date" id="date-picker" class="date-input" value="${selectedDate}" />
      <button type="button" class="btn-secondary" id="today-btn" ${selectedDate === todayISO ? 'disabled' : ''}>Hoy</button>
      <button type="button" class="btn-secondary" id="calendar-toggle-btn">📅</button>
    </div>
    <div id="calendar-container" class="calendar-container" style="display:${calendarOpen ? 'block' : 'none'}"></div>
  `;

  if (!dayPlan || dayPlan.rest || dayPlan.exercises.length === 0) {
    container.innerHTML = `
      ${topBarHtml}
      <div class="today-header">
        <h2>${formatDateHuman(selectedDate)}</h2>
      </div>
      <div class="rest-card">
        <p class="rest-emoji">💤</p>
        <p>${dayPlan && dayPlan.rest ? 'Descanso.' : 'No hay ejercicios configurados para este día.'}</p>
        <p class="rest-hint">Puedes editar los días de tu rutina en la pestaña "Rutina".</p>
      </div>
    `;
    bindTopBar(container);
    return;
  }

  const entriesByExerciseId = new Map(currentSession.entries.map((e) => [e.exerciseId, e]));
  const lastEntriesByExerciseId = new Map(
    (lastSession ? lastSession.entries : []).map((e) => [e.exerciseId, e])
  );

  const cardsHtml = dayPlan.exercises
    .map((exercise) => {
      const entry = entriesByExerciseId.get(exercise.id);
      const lastEntry = lastEntriesByExerciseId.get(exercise.id);
      const rows = [];
      for (let i = 0; i < exercise.sets; i++) {
        const savedSet = entry && entry.sets[i];
        const lastSet = lastEntry && lastEntry.sets[i];
        const weightVal = savedSet ? savedSet.weight : '';
        const repsVal = savedSet ? savedSet.reps : '';
        const refText = lastSet && (lastSet.weight !== '' || lastSet.reps !== '')
          ? `Última vez: ${lastSet.weight || '–'} kg × ${lastSet.reps || '–'}`
          : 'Sin referencia previa';
        rows.push(`
          <div class="set-row" data-exercise="${exercise.id}" data-set="${i}">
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
      const notesVal = entry ? entry.notes || '' : '';
      return `
        <div class="exercise-card">
          <div class="exercise-head">
            <div>
              <h3>${escapeHtml(exercise.name)}</h3>
              ${exercise.muscle ? `<span class="exercise-muscle">${escapeHtml(exercise.muscle)}</span>` : ''}
            </div>
            <span class="exercise-target">${exercise.sets} series · ${escapeHtml(exercise.reps)} reps</span>
          </div>
          <div class="sets-list">${rows.join('')}</div>
          <div class="notes-wrap">
            <label class="notes-label">Notas</label>
            <textarea class="notes-input" data-exercise="${exercise.id}" rows="2" placeholder="Fallo técnico, sensaciones, subir peso...">${escapeHtml(notesVal)}</textarea>
          </div>
          <button type="button" class="chart-toggle-btn" data-exercise="${exercise.id}">📈 Ver progreso</button>
          <div class="chart-container" data-exercise="${exercise.id}" style="display:none"></div>
        </div>
      `;
    })
    .join('');

  container.innerHTML = `
    ${topBarHtml}
    <div class="today-header">
      <h2>${formatDateHuman(selectedDate)}</h2>
      ${dayPlan.title ? `<p class="today-subtitle">${escapeHtml(dayPlan.title)}</p>` : ''}
      <span class="save-indicator" id="save-indicator"></span>
    </div>
    <div id="exercise-cards">${cardsHtml}</div>
    <button type="button" class="btn-secondary" id="clear-day-btn">Vaciar el registro de este día</button>
  `;

  bindTopBar(container);

  container.querySelectorAll('.set-row input').forEach((input) => {
    input.addEventListener('input', onInputChange);
  });

  container.querySelectorAll('.notes-input').forEach((textarea) => {
    textarea.addEventListener('input', onNotesChange);
  });

  container.querySelectorAll('.chart-toggle-btn').forEach((btn) => {
    btn.addEventListener('click', onChartToggleClick);
  });

  const clearBtn = container.querySelector('#clear-day-btn');
  clearBtn.addEventListener('click', () => {
    if (!confirm('¿Vaciar todo lo registrado este día?')) return;
    clearTimeout(saveTimer);
    saveTimer = null;
    deleteSession(selectedDate);
    renderToday(container);
  });

  buildEntriesFromDom(dayPlan);
}

function startOfMonth(date) {
  return new Date(date.getFullYear(), date.getMonth(), 1);
}

function bindTopBar(container) {
  const dateInput = container.querySelector('#date-picker');
  dateInput.addEventListener('change', () => {
    if (!dateInput.value) return;
    flushPendingToday();
    selectedDate = dateInput.value;
    calendarViewDate = startOfMonth(parseDateISO(selectedDate));
    renderToday(container);
  });

  const todayBtn = container.querySelector('#today-btn');
  todayBtn.addEventListener('click', () => {
    flushPendingToday();
    selectedDate = formatDateISO(new Date());
    calendarViewDate = startOfMonth(parseDateISO(selectedDate));
    renderToday(container);
  });

  const calToggleBtn = container.querySelector('#calendar-toggle-btn');
  calToggleBtn.addEventListener('click', () => {
    flushPendingToday();
    calendarOpen = !calendarOpen;
    renderToday(container);
  });

  const calContainer = container.querySelector('#calendar-container');
  if (calendarOpen && calContainer) {
    bindCalendar(calContainer, calendarViewDate, selectedDate, {
      onSelectDate: (dateStr) => {
        flushPendingToday();
        selectedDate = dateStr;
        calendarViewDate = startOfMonth(parseDateISO(dateStr));
        calendarOpen = false;
        renderToday(container);
      },
      onMonthChange: (newViewDate) => {
        flushPendingToday();
        calendarViewDate = newViewDate;
        renderToday(container);
      },
    });
  }
}

function buildEntriesFromDom(dayPlan) {
  currentSession.entries = dayPlan.exercises.map((exercise) => {
    const sets = [];
    for (let i = 0; i < exercise.sets; i++) {
      const row = document.querySelector(`.set-row[data-exercise="${exercise.id}"][data-set="${i}"]`);
      const weight = row ? row.querySelector('.input-weight').value : '';
      const reps = row ? row.querySelector('.input-reps').value : '';
      sets.push({ weight, reps });
    }
    const notesEl = document.querySelector(`.notes-input[data-exercise="${exercise.id}"]`);
    const notes = notesEl ? notesEl.value : '';
    return { exerciseId: exercise.id, exerciseName: exercise.name, sets, notes };
  });
}

function findOrCreateEntry(exerciseId) {
  let entry = currentSession.entries.find((en) => en.exerciseId === exerciseId);
  if (!entry) {
    entry = { exerciseId, exerciseName: '', sets: [], notes: '' };
    currentSession.entries.push(entry);
  }
  return entry;
}

function onInputChange(e) {
  const row = e.target.closest('.set-row');
  const exerciseId = row.dataset.exercise;
  const setIdx = Number(row.dataset.set);
  const weight = row.querySelector('.input-weight').value;
  const reps = row.querySelector('.input-reps').value;

  const entry = findOrCreateEntry(exerciseId);
  entry.sets[setIdx] = { weight, reps };

  scheduleSave();
}

function onNotesChange(e) {
  const exerciseId = e.target.dataset.exercise;
  const entry = findOrCreateEntry(exerciseId);
  entry.notes = e.target.value;
  scheduleSave();
}

function onChartToggleClick(e) {
  const exerciseId = e.target.dataset.exercise;
  const chartContainer = document.querySelector(`.chart-container[data-exercise="${exerciseId}"]`);
  const isOpen = chartContainer.style.display !== 'none';
  if (isOpen) {
    chartContainer.style.display = 'none';
    e.target.textContent = '📈 Ver progreso';
  } else {
    chartContainer.style.display = 'block';
    e.target.textContent = '📉 Ocultar progreso';
    renderExerciseChart(chartContainer, exerciseId);
  }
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
