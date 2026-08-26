import { renderToday } from './today.js';
import { renderRoutine } from './routine.js';
import { renderHistory } from './history.js';
import { renderSettings } from './settings.js';

const TABS = {
  hoy: { label: 'Hoy', render: renderToday },
  rutina: { label: 'Rutina', render: renderRoutine },
  historial: { label: 'Historial', render: renderHistory },
  ajustes: { label: 'Ajustes', render: renderSettings },
};

const appEl = document.getElementById('app');
const navEl = document.getElementById('bottom-nav');

function currentTab() {
  const hash = location.hash.replace('#', '');
  return TABS[hash] ? hash : 'hoy';
}

function renderNav() {
  navEl.innerHTML = Object.entries(TABS)
    .map(
      ([key, tab]) => `
        <a href="#${key}" class="nav-item ${key === currentTab() ? 'active' : ''}" data-key="${key}">
          <span>${tab.label}</span>
        </a>
      `
    )
    .join('');
}

function renderCurrentTab() {
  const key = currentTab();
  renderNav();
  appEl.innerHTML = '';
  TABS[key].render(appEl);
}

window.addEventListener('hashchange', renderCurrentTab);
window.addEventListener('DOMContentLoaded', () => {
  if (!location.hash) location.hash = '#hoy';
  renderCurrentTab();
});
