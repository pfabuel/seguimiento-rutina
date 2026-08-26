import { getRoutine, saveRoutine } from './storage.js';
import { DAY_KEYS, DAY_LABELS, uid, escapeHtml } from './utils.js';

let routine = null;
let saveTimer = null;

// El objeto routine ya está al día en memoria en cada pulsación; esto solo
// adelanta la escritura a localStorage que el debounce retrasaba, para no
// perder la última pulsación al cambiar de pestaña.
export function flushPendingRoutine() {
  if (saveTimer) {
    clearTimeout(saveTimer);
    saveTimer = null;
    if (routine) saveRoutine(routine);
  }
}

export function renderRoutine(container) {
  routine = getRoutine();

  container.innerHTML = `
    <div class="routine-header">
      <h2>Tu rutina semanal</h2>
      <span class="save-indicator" id="routine-save-indicator"></span>
    </div>
    <div id="days-list">${DAY_KEYS.map(dayCardHtml).join('')}</div>
  `;

  container.querySelectorAll('.day-card').forEach((card) => bindDayCard(card));
}

function dayCardHtml(dayKey) {
  const day = routine[dayKey];
  return `
    <div class="day-card" data-day="${dayKey}">
      <div class="day-card-head">
        <h3>${DAY_LABELS[dayKey]}</h3>
        <label class="rest-toggle">
          <input type="checkbox" class="rest-checkbox" ${day.rest ? 'checked' : ''} />
          Descanso
        </label>
      </div>
      <input
        type="text"
        class="day-title-input"
        placeholder="Título del día (opcional, ej. Empuje)"
        value="${escapeHtml(day.title)}"
        ${day.rest ? 'disabled' : ''}
      />
      <div class="exercises-list" ${day.rest ? 'style="display:none"' : ''}>
        ${day.exercises.map((ex) => exerciseRowHtml(ex)).join('')}
      </div>
      <button type="button" class="btn-add-exercise" ${day.rest ? 'style="display:none"' : ''}>
        + Añadir ejercicio
      </button>
    </div>
  `;
}

function exerciseRowHtml(ex) {
  return `
    <div class="exercise-row" data-id="${ex.id}">
      <input type="text" class="ex-name" placeholder="Nombre del ejercicio" value="${escapeHtml(ex.name)}" />
      <input type="text" class="ex-muscle" placeholder="Músculo (opcional)" value="${escapeHtml(ex.muscle || '')}" />
      <input type="number" class="ex-sets" placeholder="Series" min="1" value="${ex.sets}" />
      <input type="text" class="ex-reps" placeholder="Reps (ej. 8-12)" value="${escapeHtml(ex.reps)}" />
      <button type="button" class="btn-remove-exercise" title="Eliminar ejercicio">✕</button>
    </div>
  `;
}

function bindDayCard(card) {
  const dayKey = card.dataset.day;

  const restCheckbox = card.querySelector('.rest-checkbox');
  restCheckbox.addEventListener('change', () => {
    routine[dayKey].rest = restCheckbox.checked;
    const titleInput = card.querySelector('.day-title-input');
    const exList = card.querySelector('.exercises-list');
    const addBtn = card.querySelector('.btn-add-exercise');
    titleInput.disabled = restCheckbox.checked;
    exList.style.display = restCheckbox.checked ? 'none' : '';
    addBtn.style.display = restCheckbox.checked ? 'none' : '';
    scheduleSave();
  });

  const titleInput = card.querySelector('.day-title-input');
  titleInput.addEventListener('input', () => {
    routine[dayKey].title = titleInput.value;
    scheduleSave();
  });

  card.querySelectorAll('.exercise-row').forEach((row) => bindExerciseRow(row, dayKey));

  const addBtn = card.querySelector('.btn-add-exercise');
  addBtn.addEventListener('click', () => {
    const newEx = { id: uid(), name: '', muscle: '', sets: 3, reps: '' };
    routine[dayKey].exercises.push(newEx);
    scheduleSave();
    const list = card.querySelector('.exercises-list');
    const wrapper = document.createElement('div');
    wrapper.innerHTML = exerciseRowHtml(newEx);
    const row = wrapper.firstElementChild;
    list.appendChild(row);
    bindExerciseRow(row, dayKey);
    row.querySelector('.ex-name').focus();
  });
}

function bindExerciseRow(row, dayKey) {
  const id = row.dataset.id;

  const getExercise = () => routine[dayKey].exercises.find((e) => e.id === id);

  row.querySelector('.ex-name').addEventListener('input', (e) => {
    getExercise().name = e.target.value;
    scheduleSave();
  });
  row.querySelector('.ex-muscle').addEventListener('input', (e) => {
    getExercise().muscle = e.target.value;
    scheduleSave();
  });
  row.querySelector('.ex-sets').addEventListener('input', (e) => {
    getExercise().sets = Math.max(1, Number(e.target.value) || 1);
    scheduleSave();
  });
  row.querySelector('.ex-reps').addEventListener('input', (e) => {
    getExercise().reps = e.target.value;
    scheduleSave();
  });
  row.querySelector('.btn-remove-exercise').addEventListener('click', () => {
    routine[dayKey].exercises = routine[dayKey].exercises.filter((e) => e.id !== id);
    row.remove();
    scheduleSave();
  });
}

function scheduleSave() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    saveRoutine(routine);
    flashSaved();
  }, 300);
}

function flashSaved() {
  const indicator = document.getElementById('routine-save-indicator');
  if (!indicator) return;
  indicator.textContent = 'Guardado ✓';
  indicator.classList.add('visible');
  setTimeout(() => indicator.classList.remove('visible'), 1500);
}
