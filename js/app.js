import { renderToday, flushPendingToday } from './today.js';
import { renderRoutine, flushPendingRoutine } from './routine.js';
import { renderHistory } from './history.js';
import { renderSettings } from './settings.js';

const TABS = {
  hoy: { label: 'Hoy', render: renderToday, flush: flushPendingToday },
  rutina: { label: 'Rutina', render: renderRoutine, flush: flushPendingRoutine },
  historial: { label: 'Historial', render: renderHistory },
  ajustes: { label: 'Ajustes', render: renderSettings },
};

const appEl = document.getElementById('app');
const navEl = document.getElementById('bottom-nav');

let activeTabKey = null;

function currentTab() {
  const hash = location.hash.replace('#', '');
  return TABS[hash] ? hash : 'hoy';
}

function flushActiveTab() {
  if (activeTabKey && TABS[activeTabKey].flush) TABS[activeTabKey].flush();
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
  flushActiveTab();
  const key = currentTab();
  activeTabKey = key;
  renderNav();
  appEl.innerHTML = '';
  TABS[key].render(appEl);
}

window.addEventListener('hashchange', renderCurrentTab);
window.addEventListener('beforeunload', flushActiveTab);
window.addEventListener('DOMContentLoaded', () => {
  if (!location.hash) location.hash = '#hoy';
  renderCurrentTab();
});
