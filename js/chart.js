import { getSessions } from './storage.js';

// Para cada sesión guardada de este ejercicio: el peso máximo levantado (con
// sus reps) y el volumen total (peso × reps sumado de todas las series).
function collectExercisePoints(exerciseId) {
  const points = [];
  getSessions().forEach((session) => {
    const entry = session.entries.find((e) => e.exerciseId === exerciseId);
    if (!entry) return;
    let maxWeight = null;
    let maxReps = null;
    let volume = 0;
    entry.sets.forEach((s) => {
      const w = parseFloat(s.weight);
      const r = parseInt(s.reps, 10);
      if (!isNaN(w) && !isNaN(r) && w > 0) {
        volume += w * r;
        if (maxWeight === null || w > maxWeight || (w === maxWeight && r > maxReps)) {
          maxWeight = w;
          maxReps = r;
        }
      }
    });
    if (maxWeight !== null) {
      points.push({ date: session.date, weight: maxWeight, reps: maxReps, volume });
    }
  });
  points.sort((a, b) => (a.date < b.date ? -1 : 1));
  return points;
}

function formatMetricValue(v, metric) {
  const rounded = Math.round(v * 10) / 10;
  return metric === 'volume' ? `${Math.round(rounded)} kg` : `${rounded} kg`;
}

function buildSvg(points, metric) {
  const width = 320;
  const height = 150;
  const padL = 38;
  const padR = 10;
  const padT = 16;
  const padB = 24;
  const plotW = width - padL - padR;
  const plotH = height - padT - padB;

  const values = points.map((p) => (metric === 'volume' ? p.volume : p.weight));
  const rawMin = Math.min(...values);
  const rawMax = Math.max(...values);
  let minV = rawMin;
  let maxV = rawMax;
  if (minV === maxV) {
    minV -= 1;
    maxV += 1;
  } else {
    const pad = (maxV - minV) * 0.15;
    minV -= pad;
    maxV += pad;
  }

  const xFor = (i) => (points.length === 1 ? padL + plotW / 2 : padL + (i / (points.length - 1)) * plotW);
  const yFor = (v) => padT + plotH - ((v - minV) / (maxV - minV)) * plotH;

  const linePath = points
    .map((p, i) => {
      const v = metric === 'volume' ? p.volume : p.weight;
      return `${i === 0 ? 'M' : 'L'}${xFor(i).toFixed(1)},${yFor(v).toFixed(1)}`;
    })
    .join(' ');

  const labelEvery = Math.max(1, Math.ceil(points.length / 5));
  const xLabels = points
    .map((p, i) => {
      if (i % labelEvery !== 0 && i !== points.length - 1) return '';
      const parts = p.date.split('-');
      return `<text x="${xFor(i).toFixed(1)}" y="${height - 6}" class="chart-x-label" text-anchor="middle">${parts[2]}/${parts[1]}</text>`;
    })
    .join('');

  const dots = points
    .map((p, i) => {
      const v = metric === 'volume' ? p.volume : p.weight;
      return `<circle class="chart-dot" cx="${xFor(i).toFixed(1)}" cy="${yFor(v).toFixed(1)}" r="4" data-idx="${i}"></circle>`;
    })
    .join('');

  const baselineY = padT + plotH;

  return `
    <svg viewBox="0 0 ${width} ${height}" class="chart-svg" preserveAspectRatio="xMidYMid meet" role="img" aria-label="Evolución">
      <line x1="${padL}" y1="${baselineY}" x2="${width - padR}" y2="${baselineY}" class="chart-baseline" />
      <text x="2" y="${padT + 4}" class="chart-y-label">${formatMetricValue(rawMax, metric)}</text>
      <text x="2" y="${baselineY}" class="chart-y-label">${formatMetricValue(rawMin, metric)}</text>
      <path d="${linePath}" class="chart-line"></path>
      ${dots}
      ${xLabels}
    </svg>
  `;
}

export function renderExerciseChart(container, exerciseId) {
  const points = collectExercisePoints(exerciseId);
  const metric = container.dataset.metric || 'weight';
  container.dataset.metric = metric;

  if (points.length < 2) {
    container.innerHTML = '<p class="chart-empty">Necesitas al menos 2 sesiones registradas de este ejercicio para ver la evolución.</p>';
    return;
  }

  container.innerHTML = `
    <div class="chart-toggle-metric">
      <button type="button" class="chart-metric-btn ${metric === 'weight' ? 'active' : ''}" data-metric="weight">Peso máximo</button>
      <button type="button" class="chart-metric-btn ${metric === 'volume' ? 'active' : ''}" data-metric="volume">Volumen</button>
    </div>
    <div class="chart-plot">
      ${buildSvg(points, metric)}
      <div class="chart-tooltip" style="display:none"></div>
    </div>
  `;

  container.querySelectorAll('.chart-metric-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      container.dataset.metric = btn.dataset.metric;
      renderExerciseChart(container, exerciseId);
    });
  });

  bindTooltips(container, points, metric);
}

function bindTooltips(container, points, metric) {
  const svg = container.querySelector('.chart-svg');
  const tooltip = container.querySelector('.chart-tooltip');
  const viewBox = svg.viewBox.baseVal;

  svg.querySelectorAll('.chart-dot').forEach((dot) => {
    dot.addEventListener('click', (e) => {
      e.stopPropagation();
      const idx = Number(dot.dataset.idx);
      const p = points[idx];
      const cx = parseFloat(dot.getAttribute('cx'));
      const cy = parseFloat(dot.getAttribute('cy'));
      const leftPct = (cx / viewBox.width) * 100;
      const topPct = (cy / viewBox.height) * 100;
      const parts = p.date.split('-');
      const valueText = metric === 'volume' ? `${Math.round(p.volume)} kg vol.` : `${p.weight} kg × ${p.reps}`;
      tooltip.textContent = `${parts[2]}/${parts[1]}: ${valueText}`;
      tooltip.style.left = `${leftPct}%`;
      tooltip.style.top = `${topPct}%`;
      tooltip.style.display = 'block';
    });
  });

  container.addEventListener('click', (e) => {
    if (!e.target.classList.contains('chart-dot')) tooltip.style.display = 'none';
  });
}
