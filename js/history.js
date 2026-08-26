import { getSessions, deleteSession, sessionHasData } from './storage.js';
import { DAY_LABELS, formatDateHuman, escapeHtml } from './utils.js';

export function renderHistory(container) {
  const sessions = getSessions()
    .filter(sessionHasData)
    .sort((a, b) => (a.date < b.date ? 1 : -1));

  if (sessions.length === 0) {
    container.innerHTML = `
      <div class="history-header"><h2>Historial</h2></div>
      <div class="empty-state">
        <p>Todavía no has registrado ninguna sesión.</p>
      </div>
    `;
    return;
  }

  container.innerHTML = `
    <div class="history-header"><h2>Historial</h2></div>
    <div id="history-list">
      ${sessions.map(sessionCardHtml).join('')}
    </div>
  `;

  container.querySelectorAll('.history-card').forEach((card) => {
    card.querySelector('.history-card-head').addEventListener('click', () => {
      card.classList.toggle('open');
    });
    card.querySelector('.btn-delete-session').addEventListener('click', (e) => {
      e.stopPropagation();
      if (!confirm('¿Eliminar esta sesión del historial?')) return;
      deleteSession(card.dataset.date);
      renderHistory(container);
    });
  });
}

function sessionCardHtml(session) {
  const entriesWithData = session.entries.filter((e) =>
    e.sets.some((s) => s.weight !== '' || s.reps !== '')
  );
  return `
    <div class="history-card" data-date="${session.date}">
      <div class="history-card-head">
        <div>
          <strong>${formatDateHuman(session.date)}</strong>
          <span class="history-day-badge">${DAY_LABELS[session.dayKey] || ''}</span>
        </div>
        <button type="button" class="btn-delete-session" title="Eliminar">🗑</button>
      </div>
      <div class="history-card-body">
        ${entriesWithData
          .map(
            (e) => `
          <div class="history-exercise">
            <span class="history-exercise-name">${escapeHtml(e.exerciseName)}</span>
            <span class="history-sets">
              ${e.sets
                .filter((s) => s.weight !== '' || s.reps !== '')
                .map((s) => `${s.weight || '–'}kg×${s.reps || '–'}`)
                .join(' · ')}
            </span>
          </div>
          ${e.notes ? `<div class="history-note">📝 ${escapeHtml(e.notes)}</div>` : ''}
        `
          )
          .join('')}
      </div>
    </div>
  `;
}
