import { getLoggedDates } from './storage.js';
import { formatDateISO } from './utils.js';

const MONTH_NAMES = [
  'enero', 'febrero', 'marzo', 'abril', 'mayo', 'junio',
  'julio', 'agosto', 'septiembre', 'octubre', 'noviembre', 'diciembre',
];
const WEEKDAY_LABELS = ['L', 'M', 'X', 'J', 'V', 'S', 'D'];

export function calendarHtml(viewDate, selectedDate) {
  const year = viewDate.getFullYear();
  const month = viewDate.getMonth();
  const loggedDates = getLoggedDates();
  const todayISO = formatDateISO(new Date());

  const firstDay = new Date(year, month, 1);
  let startDow = firstDay.getDay(); // 0=Dom..6=Sáb
  startDow = startDow === 0 ? 7 : startDow; // 1=Lun..7=Dom
  const daysInMonth = new Date(year, month + 1, 0).getDate();

  let cells = '';
  for (let i = 1; i < startDow; i++) {
    cells += `<span class="cal-cell cal-empty"></span>`;
  }
  for (let d = 1; d <= daysInMonth; d++) {
    const dateStr = `${year}-${String(month + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
    const classes = ['cal-cell'];
    if (loggedDates.has(dateStr)) classes.push('logged');
    if (dateStr === todayISO) classes.push('today');
    if (dateStr === selectedDate) classes.push('selected');
    cells += `<button type="button" class="${classes.join(' ')}" data-date="${dateStr}">${d}</button>`;
  }

  return `
    <div class="calendar-widget">
      <div class="cal-header">
        <button type="button" class="cal-nav-btn" id="cal-prev" aria-label="Mes anterior">‹</button>
        <span class="cal-title">${MONTH_NAMES[month]} ${year}</span>
        <button type="button" class="cal-nav-btn" id="cal-next" aria-label="Mes siguiente">›</button>
      </div>
      <div class="cal-grid cal-grid-labels">
        ${WEEKDAY_LABELS.map((l) => `<span>${l}</span>`).join('')}
      </div>
      <div class="cal-grid">${cells}</div>
    </div>
  `;
}

// Inserta el calendario en `container` y conecta la navegación de mes y la
// selección de día. `onSelectDate(dateStr)` y `onMonthChange(newViewDate)`
// son responsables de re-renderizar con el nuevo estado.
export function bindCalendar(container, viewDate, selectedDate, { onSelectDate, onMonthChange }) {
  container.innerHTML = calendarHtml(viewDate, selectedDate);
  container.querySelector('#cal-prev').addEventListener('click', () => {
    onMonthChange(new Date(viewDate.getFullYear(), viewDate.getMonth() - 1, 1));
  });
  container.querySelector('#cal-next').addEventListener('click', () => {
    onMonthChange(new Date(viewDate.getFullYear(), viewDate.getMonth() + 1, 1));
  });
  container.querySelectorAll('.cal-cell[data-date]').forEach((btn) => {
    btn.addEventListener('click', () => onSelectDate(btn.dataset.date));
  });
}
