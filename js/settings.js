import { exportData, importData, resetAllData } from './storage.js';

export function renderSettings(container) {
  container.innerHTML = `
    <div class="settings-header"><h2>Ajustes</h2></div>
    <div class="settings-section">
      <h3>Copia de seguridad</h3>
      <p class="settings-hint">
        Todos los datos se guardan en este navegador (localStorage). Si cambias de
        dispositivo o navegador, exporta un archivo de respaldo e impórtalo en el otro.
      </p>
      <div class="settings-actions">
        <button type="button" class="btn-secondary" id="export-btn">Exportar datos (.json)</button>
        <label class="btn-secondary file-label">
          Importar datos (.json)
          <input type="file" id="import-input" accept="application/json" hidden />
        </label>
      </div>
    </div>
    <div class="settings-section">
      <h3>Zona de peligro</h3>
      <button type="button" class="btn-danger" id="reset-btn">Borrar todos los datos</button>
    </div>
  `;

  container.querySelector('#export-btn').addEventListener('click', () => {
    const blob = new Blob([exportData()], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `rutina-backup-${new Date().toISOString().slice(0, 10)}.json`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  });

  container.querySelector('#import-input').addEventListener('change', (e) => {
    const file = e.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        importData(reader.result);
        alert('Datos importados correctamente.');
        location.hash = '#hoy';
        location.reload();
      } catch (err) {
        alert('El archivo no es válido.');
      }
    };
    reader.readAsText(file);
  });

  container.querySelector('#reset-btn').addEventListener('click', () => {
    if (!confirm('Esto borrará tu rutina y todo el historial. ¿Continuar?')) return;
    resetAllData();
    location.reload();
  });
}
