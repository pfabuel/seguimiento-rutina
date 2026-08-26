# seguimiento-rutina

Aplicación web para llevar el seguimiento de tu rutina de gimnasio: define qué
ejercicios y series tocan cada día de la semana, apunta el peso y las
repeticiones de cada serie, y la semana siguiente la app te muestra como
referencia lo que hiciste la última vez ese mismo día.

Es una web estática (HTML/CSS/JavaScript, sin frameworks ni build) que guarda
todo en el `localStorage` del navegador, así que funciona sin backend ni
conexión a internet una vez cargada.

## Cómo usarla

**Opción rápida**: `standalone.html` es la app entera empaquetada en un único
archivo. Súbelo a cualquier hosting estático (GitHub Pages, Netlify, Vercel,
un hosting propio...) y abre la URL resultante desde el móvil — los datos se
quedan guardados en ese navegador entre usos, siempre que sea la misma URL y
no se borren los datos del sitio.

**Desarrollo**: los archivos `index.html` + `css/` + `js/` son la versión
modular (más cómoda para editar código). Para probarla localmente:

```bash
npx http-server -p 8080
```

y abrir `http://localhost:8080` en el navegador. También se puede desplegar
igual que `standalone.html` en cualquier hosting estático.

## Secciones

- **Hoy**: según el día de la semana, muestra los ejercicios y series que
  tocan, con un hueco para el peso y las repeticiones de cada serie. Debajo de
  cada serie aparece la referencia de la última vez que hiciste ese mismo día
  ("Última vez: 60 kg × 10"), y el propio campo se rellena como placeholder
  con ese valor. Se guarda automáticamente mientras escribes. Un selector de
  fecha y un calendario desplegable (📅) permiten ver o rellenar cualquier
  día, no solo el de hoy — el calendario marca los días que ya tienen
  entrenamiento registrado.
- **Rutina**: edita los ejercicios, músculo trabajado, series y repeticiones
  objetivo de cada día de la semana, o marca un día como descanso. Trae
  precargada una rutina PPL de 5 días (Empuje / Tracción / Piernas).
- **Historial**: repasa las sesiones registradas, con el detalle de cada
  serie, y elimina las que quieras.
- **Ajustes**: exporta un backup en `.json` o impórtalo (útil al cambiar de
  navegador o dispositivo, ya que los datos viven en `localStorage`), y borra
  todos los datos si lo necesitas.

## Datos

Los datos se guardan en el navegador (`localStorage`), no en un servidor. Si
borras los datos del sitio en el navegador, o cambias de navegador/dispositivo,
perderás el progreso salvo que hayas exportado un backup desde Ajustes.
