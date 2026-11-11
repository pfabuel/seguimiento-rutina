# Genshin Tracker

App Android (APK instalable, uso personal) para seguir el progreso en **Genshin Impact**: personajes, armas, materiales, objetivos, inventario, qué farmear hoy y estimación de resina. Toda la interfaz está en español y funciona **sin conexión** (solo descarga imágenes, que guarda en caché, y usa internet si importas tu UID).

> Herramienta **no oficial**. Genshin Impact, sus imágenes y textos son propiedad de HoYoverse.

---

## 1. Instalar el APK en el móvil

1. Pásate el archivo `.apk` al móvil (por WhatsApp, Telegram, correo, Google Drive, cable USB…).
2. Ábrelo desde el móvil (toca la notificación de descarga o búscalo en la app **Archivos → Descargas**).
3. La primera vez Android te avisará de que no puede instalar apps de **orígenes desconocidos**:
   - Pulsa **Ajustes** en el aviso.
   - Activa **Permitir de esta fuente** para la app desde la que lo abres (Archivos, Chrome, WhatsApp…).
   - Vuelve atrás y pulsa **Instalar**.
   - Según la marca, la ruta manual es: *Ajustes → Aplicaciones → Acceso especial → Instalar apps desconocidas* (Samsung: *Ajustes → Aplicaciones → ⋮ → Acceso especial → Instalar aplicaciones desconocidas*; Xiaomi: *Ajustes → Privacidad → Fuentes desconocidas*).
4. Si aparece **Google Play Protect** diciendo que la app es desconocida, pulsa **Más detalles → Instalar de todas formas**. Es normal en apps que no vienen de Google Play.
5. Abre **Genshin Tracker**. Requiere Android 8.0 o superior.

### Debug o release, ¿cuál instalo?

| APK | Para qué |
|---|---|
| `genshin-tracker-release.apk` | **El que se usa normalmente.** Firmado con el keystore propio; las actualizaciones se instalan encima sin perder datos. |
| `genshin-tracker-debug.apk` | Para pruebas. Se instala como app aparte («Genshin Tracker» con id `.debug`) y no comparte datos con la release. |

### Actualizar la app

Instala el APK nuevo encima del anterior. **Debe estar firmado con el mismo keystore**; si no, Android obliga a desinstalar (y se pierden los datos). Por si acaso, antes de actualizar haz **Ajustes → Copia de seguridad → Exportar**.

---

## 2. Qué hace la app

- **Inicio**: día de juego con cuenta atrás al reinicio (04:00 del servidor), resina estimada con aviso de resina llena, farmeo de hoy, objetivos más cerca de completarse, Mora y libros de EXP que faltan, y checklist diaria que se reinicia sola.
- **Personajes**: tabla con columnas ordenables y primera columna fija, o cuadrícula de tarjetas. Búsqueda y filtros combinables (elemento, arma, rareza, región, rol, poseído, con objetivo pendiente, farmeable hoy).
- **Ficha de personaje**: Resumen (datos, *Mi progreso* y *Objetivo*), Materiales (calculadora por fase y total, descontando el inventario, con dónde y qué días se consigue cada material), Talentos, Constelaciones y Consejos (builds + notas propias).
  - Botones para **completar una ascensión o subir un talento** que ofrecen **restar los materiales del inventario**.
  - Niveles **95 y 100** (desde la 6.0, con la *Estrella Fugaz sin Dueño*).
- **Armas**: lo mismo para armas (nivel, refinamiento, objetivo, calculadora y qué personajes la suelen usar).
- **Inventario**: todos los materiales agrupados por tipo con contador (− / + / tocar el número para escribirlo).
- **Planificador**: dominios abiertos hoy y solo los materiales que necesitas, lista de la compra global con prioridades reordenables (el inventario se reparte en ese orden) y estimación de resina.
- **Ajustes**: servidor (Europa por defecto), tema oscuro/claro, copia de seguridad (exportar/importar JSON), importar personajes por **UID con Enka.Network**, versión de los datos y aviso legal.

---

## 3. Compilar la app

### Opción A — En la nube con GitHub Actions (sin instalar nada)

Cada vez que se sube código a GitHub, el workflow `.github/workflows/build.yml` pasa los tests y compila el APK.

1. Entra en el repositorio en GitHub → pestaña **Actions** → la ejecución más reciente de **Compilar APK**.
2. Abajo, en **Artifacts**, descarga `genshin-tracker-debug` (y `genshin-tracker-release` si configuraste la firma, ver §4).
3. Es un `.zip`: dentro está el `.apk`.

Para lanzarlo a mano: **Actions → Compilar APK → Run workflow**.

### Opción B — Android Studio (lo más sencillo en tu ordenador)

1. Instala [Android Studio](https://developer.android.com/studio) (trae Java y el SDK de Android).
2. **File → Open** y elige la carpeta del proyecto. Espera a que termine la sincronización de Gradle.
3. Menú **Build → Generate App Bundles or APKs → Generate APKs**. El APK queda en `app/build/outputs/apk/debug/`.
4. Para probar en tu móvil por cable: activa las **Opciones de desarrollador** (Ajustes → Información del teléfono → toca 7 veces en *Número de compilación*), activa **Depuración USB**, conecta el móvil, acepta el aviso y pulsa ▶ en Android Studio.

### Opción C — Línea de comandos

Necesitas **JDK 17 o superior** y el **Android SDK** (variable `ANDROID_HOME` o archivo `local.properties` con `sdk.dir=/ruta/al/sdk`).

```bash
./gradlew assembleDebug
```

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew assembleRelease
```

El APK release firmado sale en `app/build/outputs/apk/release/app-release.apk` (requiere la firma del §4).

---

## 4. Firma del APK release (¡no pierdas el keystore!)

El APK release se firma con un **keystore propio**: el archivo `genshin-tracker.jks` y sus contraseñas (en `keystore.properties`).

- **Guárdalo en un sitio seguro** (gestor de contraseñas, Drive privado, USB…) y **no lo subas nunca a git** (ya está en `.gitignore`).
- **Si lo pierdes**, no podrás publicar actualizaciones que se instalen encima: habría que desinstalar la app (perdiendo los datos que no estén exportados) e instalar una firmada con otra clave.

### Compilar en local con la firma

Copia `genshin-tracker.jks` a la carpeta `firma/` del proyecto y `keystore.properties` a la raíz del proyecto. `keystore.properties` contiene:

```properties
storeFile=firma/genshin-tracker.jks
storePassword=…
keyAlias=genshintracker
keyPassword=…
```

### Compilar con la firma en GitHub Actions

En GitHub: **Settings → Secrets and variables → Actions → New repository secret**, y crea:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | El keystore en base64 (ver abajo) |
| `KEYSTORE_PASSWORD` | `storePassword` de `keystore.properties` |
| `KEY_ALIAS` | `genshintracker` |
| `KEY_PASSWORD` | `keyPassword` de `keystore.properties` |

Para obtener el base64 del keystore:

```bash
base64 -w0 firma/genshin-tracker.jks
```

(En macOS: `base64 -i firma/genshin-tracker.jks`. En Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("firma\genshin-tracker.jks"))`.)

---

## 5. Actualizar los datos cuando salga una versión nueva del juego

Los datos salen del paquete npm [`genshin-db`](https://www.npmjs.com/package/genshin-db) (theBowja), en español. Hace falta [Node.js](https://nodejs.org) 20 o superior.

1. Comprueba si hay una versión nueva de `genshin-db` que cubra la nueva versión del juego:

   ```bash
   npm view genshin-db version description
   ```

2. Actualiza la dependencia, genera los datos y valida:

   ```bash
   cd data-pipeline && npm install genshin-db@latest && npm run build && npm test
   ```

   El script escribe los JSON en `app/src/main/assets/data/`. Si un personaje nuevo no tiene rol en `data-pipeline/curated/roles.json`, el script se detiene y te lo dice: añádelo (con `[]` si aún no lo sabes).

3. Sube el número de versión de la app (`versionCode` y `versionName` en `app/build.gradle.kts`), recompila (§3) e instala el APK nuevo encima.

Otros archivos del pipeline:

- `curated/roles.json`: rol habitual de cada personaje (lista vacía = «Pendiente»).
- `curated/builds-source.json`: builds recomendadas (sets, stats, armas, prioridad de talentos, equipos), con campo `fuente` y `versionJuego`. Usa nombres **en inglés** de `genshin-db`; el script los traduce al español y falla si alguno no existe. Los personajes sin entrada aparecen como «Pendiente».
- `static/`: tablas de EXP por nivel y orden de talentos de Enka. Casi nunca cambian; se refrescan con `npm run refresh-static`.

---

## 6. Detalles técnicos

- **Stack**: Kotlin, Jetpack Compose + Material 3, MVVM, Room (progreso), DataStore (ajustes), Hilt, Coil 3 (imágenes con caché en disco de hasta 300 MB), kotlinx.serialization, WorkManager (aviso de resina). minSdk 26, targetSdk 36.
- **Datos (versión 7.2)**: `genshin-db` 5.2.15, que cubre la 7.2 actual. Seis materiales de la 7.2 aún no tienen ficha en `genshin-db`: se generan con el nombre que aparece en los costes y el tipo deducido (sin «dónde se consigue»).
- **Imágenes**: desde Project Amber (`gi.yatta.moe`, tiene casi todas, incluidas las de la 7.2) y, si alguna falla, desde `enka.network` como respaldo. Se descargan la primera vez y quedan en caché, así que hace falta internet la primera vez que se ve cada imagen.
- **Validación** (`data-pipeline/test` y `app/src/test`): un 5★ de 1 a 90 suma 1+9+9+6 gemas, 46 de jefe, 168 especialidades, 18/30/36 drops comunes y 420.000 Mora; un talento de 1 a 10, 3+21+38 libros, 6/22/31 drops, 6 de jefe semanal, 1 Corona y 1.652.500 Mora. También hay tests del día de juego (reinicio a las 04:00 por servidor) y de la calculadora.
- **Resina**: máximo 200, 1 cada 8 min; dominios 20, jefes 40, semanales 30 (las 3 primeras) / 60. Los rendimientos por ejecución son **aproximados** (Nivel de Mundo 8-9) y editables en `data-pipeline/build.mjs` (`approxYield`).
- **Viajero**: una entrada por elemento. Usa libros distintos según el talento; la app muestra los costes del primero.

```
data-pipeline/        Script Node que genera los JSON + tests de validación
app/src/main/assets/data/   JSON generados (personajes, armas, materiales, builds…)
app/src/main/java/com/genshintracker/
  data/               Modelos, repositorios (assets, Room, DataStore), Enka
  domain/             Calculadora, día de juego, resina, planificador (puro Kotlin, con tests)
  ui/                 Pantallas Compose (inicio, personajes, armas, inventario, planificador, ajustes)
  notifications/      Aviso de resina llena
.github/workflows/    Compilación en la nube
```
