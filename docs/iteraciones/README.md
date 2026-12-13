# Traceroute de iteraciones

Cada iteración es **un solo cambio atómico** con su propio fichero `IT-XX-*.md`, que funciona
como traza (traceroute) de lo que se pidió, se preguntó, se hizo y salió.

Contexto de la app: [`../CONTEXTO.md`](../CONTEXTO.md). Plantilla: [`PLANTILLA.md`](PLANTILLA.md).

## Reglas (obligatorias)

1. **No salir de esta carpeta** (`Spotui/`). Nada se lee ni escribe fuera del repo.
2. **Preguntar siempre al usuario** antes de tocar nada: se presenta el *qué hacer* y se espera
   un "sí". Si la respuesta es "no" o "cambia X", se actualiza el fichero y se vuelve a preguntar.
3. **Un cambio por iteración, sin subcambios.** Si al hacerla aparece otro cambio necesario,
   **no se hace**: se apunta en *Sugerencias* como nueva iteración candidata y se cierra la actual.
   Esto evita la iteración infinita.
4. **Si el cambio no cabe en una iteración, se parte** en varias antes de empezar, nunca durante.
5. **Criterio de parada**: la iteración termina cuando se obtiene la *Salida esperada* o cuando
   falla una vez. Un fallo no se arregla dentro de la misma iteración: se registra y se propone
   una nueva.
6. Al terminar, se rellena el *Registro* (estado, fecha, resultado real, commit si lo hay).

## Estados

`⏳ Pendiente` · `⏸️ Aplazada` · `❓ Esperando usuario` · `🔧 En curso` · `✅ Hecha` · `❌ Fallida` · `🚫 Descartada`

## Índice

### Fase 1 · base `Spotui/Spotui` 1.6 (cerrada, archivada en la rama `archivo/original-1.6`)

Se conserva como historial. Las que siguen teniendo sentido se rehacen en la fase 2 (ver la
correspondencia más abajo).

| ID | Título | Tipo | Depende de | Estado |
|---|---|---|---|---|
| [IT-01](IT-01-baseline-build-tests.md) | Comprobar que compila y pasan los tests | Verificación | — | ✅ |
| [IT-02](IT-02-decidir-update-checker.md) | Decidir qué `UpdateChecker` se queda | Decisión | IT-01 | ✅ |
| [IT-09](IT-09-update-checker-releases-latest.md) | Apuntar `data/update` a `Nonit0/Spotui` `releases/latest` | Código | IT-02 + 1ª release en tu fork | 🚫 (no hace falta en H4zh4n) |
| [IT-03](IT-03-migrar-badge-home.md) | Migrar el badge de Home a `data/update` | Código | IT-09 | 🚫 (no hace falta en H4zh4n) |
| [IT-10](IT-10-adaptar-update-checker-test.md) | Adaptar `UpdateCheckerTest` a `data/update` | Código | IT-03 | 🚫 (no hace falta en H4zh4n) |
| [IT-04](IT-04-borrar-update-checker-sobrante.md) | Borrar el `UpdateChecker` que sobra | Código | IT-10 | 🚫 (no hace falta en H4zh4n) |
| [IT-05](IT-05-renombrar-library-screen.md) | Renombrar `LibraryScreeen.kt` → `LibraryScreen.kt` | Código | IT-01 | ✅ |
| [IT-06](IT-06-borrar-tests-plantilla.md) | Borrar los tests de plantilla | Código | IT-01 | ✅ |
| [IT-07](IT-07-actualizar-readme.md) | Actualizar `README.md` con las funciones reales | Docs | — | ✅ |
| [IT-08](IT-08-analizar-runblocking-potoken.md) | Analizar el `runBlocking` del PoToken (sin cambiar código) | Análisis | — | ✅ |
| [IT-11](IT-11-potoken-suspend.md) | Quitar `runBlocking` de `PoTokenGenerator` (hacerlo `suspend`) | Código | IT-08 | ✅ (falta prueba manual) |
| [IT-12](IT-12-tests-modulo-spotify.md) | Ejecutar los tests de `:spotify` | Verificación | IT-01 | ✅ |
| [IT-13](IT-13-badge-home-a-nonit0.md) | Apuntar el aviso de Home a `Nonit0/Spotui` | Código | — | ✅ |
| [IT-14](IT-14-extraer-track-matcher.md) | Sacar la comparación de canciones de `SongPlayer` a `TrackMatcher.kt` | Código | — | ✅ (falta prueba manual) · rehacer → IT-27 |
| [IT-15](IT-15-tests-track-matcher.md) | Tests unitarios de `TrackMatcher` | Código | IT-14 | 🚫 (cambio de base → IT-28) |
| [IT-16](IT-16-credenciales-fuera-del-backup.md) | Sacar la cookie de YouTube y Soulseek del backup de Google | Código | — | 🚫 (cambio de base → IT-29/IT-30) |

### Fase 2 · base H4zh4n (1.5.0), rama `base-h4zh4n`

Reglas extra de esta fase:
- **Compilar y ejecutar tests lo hace el usuario en Android Studio.** Claude no lanza Gradle sin
  permiso explícito (satura el PC).
- El fichero `IT-XX-*.md` de cada iteración se crea cuando se propone, no antes, para que el
  índice se pueda reordenar sin dejar ficheros huérfanos.

| ID | Título | Qué se hace (resumen) | Tipo | Depende de | Estado |
|---|---|---|---|---|---|
| [IT-18](IT-18-base-h4zh4n-compila.md) | Traer H4zh4n a `base-h4zh4n` y comprobar que compila | — | Verificación | — | ✅ |
| [IT-19](IT-19-agp-9-4-1.md) | Subir el AGP de 9.2.1 a 9.4.1 | — | Código | IT-18 | ✅ |
| [IT-20](IT-20-contexto-base-h4zh4n.md) | Actualizar `CONTEXTO.md` a la base H4zh4n | Reescribir el contexto: módulos, fuentes de audio (lista de prioridad), login de YouTube por WebView, `UpdateChecker` único con URL configurable, tests que existen | Docs | IT-18 | ✅ |
| [IT-21](IT-21-tests-unitarios.md) | Pasar los tests unitarios | Lanzados de uno en uno con topes de RAM/CPU: 45/45 en verde (`:innertube` no tiene tests). `ProviderStreamTest` pasa pero solo YouTube resuelve (→ S16) | Verificación | IT-18 | ✅ |
| [IT-22](IT-22-actualizaciones-a-nonit0.md) | Apuntar las actualizaciones a `Nonit0/Spotui` | `DEFAULT_UPDATE_REPO_URL` (`SettingsPref.kt:36`) → `https://github.com/Nonit0/Spotui`. Sustituye a IT-09/IT-13. Sin avisos hasta la 1ª release del fork | Código | — | ✅ |
| [IT-23](IT-23-firma-ajustes-nonit0.md) | Firma de Ajustes a `Nonit0` | `SettingsScreen.kt:834-839`: `Maintained with ♥ by Hazhan Salih` → `by Nonit0`, enlace a tu fork. Créditos a H4zh4n van al README (S10) | Código | — | ✅ |
| [IT-24](IT-24-renombrar-library-screen.md) | Renombrar `LibraryScreeen.kt` → `LibraryScreen.kt` | Igual que IT-05: renombrar el fichero, sin tocar código | Código | — | ✅ |
| [IT-25](IT-25-borrar-tests-plantilla.md) | Borrar los tests de plantilla | Igual que IT-06: `ExampleUnitTest.kt` y `ExampleInstrumentedTest.kt` borrados, `androidTest/` se mantiene con `.gitkeep` | Código | IT-21 | ✅ |
| [IT-26](IT-26-potoken-runblocking.md) | Quitar `runBlocking` de `PoTokenGenerator` | Cerrada sin cambios: en H4zh4n el `runBlocking` ya tiene tiempo límite y corre en un `CompletableFuture`; hacerlo `suspend` obliga a tocar `YTPlayerUtils`. Riesgo de bloqueo de hilos → S13 | Análisis | — | 🚫 |
| [IT-27](IT-27-extraer-track-matcher.md) | Sacar la comparación de canciones de `SongPlayer` a `TrackMatcher.kt` | Igual que IT-14; movido sin cambios (l.1625-1838 + `featSearchPattern`). `SongPlayer.kt` 2612 → 2397 líneas | Código | — | ✅ |
| [IT-28](IT-28-tests-track-matcher.md) | Tests unitarios de `TrackMatcher` | 10 tests en `di/TrackMatcherTest.kt` (incluye `explicit`). Ejecutados en IT-21: 10/10 en verde | Código | IT-27 | ✅ |
| [IT-29](IT-29-credenciales-fuera-del-backup.md) | Sacar las credenciales del backup de Google | `spotify_session`, `Deezer` y `SpotiflacSession` excluidos en `backup_rules.xml` y `data_extraction_rules.xml` (cloud + device-transfer) | Código | — | ✅ |
| [IT-30](IT-30-cookie-youtube-backup.md) | Mover la cookie de YouTube a su propio fichero y excluirlo del backup | Cerrada sin cambios: las funciones de la cookie no se usan, no hay login de YouTube (`YouTube.cookie = null`). Funciones sin uso → S15 | Análisis | IT-29 | 🚫 |
| [IT-31](IT-31-commits-rmno21.md) | Revisar los 4 commits de RMNO21 contra H4zh4n | 3 aplican limpio; `bfe4bdc` no por `UpdateChecker` (OkHttp en H4zh4n). Bug real: seek en Deezer (`f1631c8`). Qué commits se traen: decisión del usuario | Análisis | — | ✅ |
| [IT-32](IT-32-decidir-soulseek.md) | Decidir si se trae Soulseek | No se trae: P2P (IP visible), cuenta automática, ~30 MB/canción y H4zh4n no tiene el *upgrade*. Queda como S18 | Decisión | IT-31 | 🚫 |
| [IT-33](IT-33-deezer-seek-canvas.md) | Traer `f1631c8`: salto al final en Deezer + lector de Canvas | Cherry-pick. Arregla el `IllegalArgumentException` al saltar al último trozo en Deezer | Código | IT-31 | ✅ |
| [IT-34](IT-34-concurrencia-rmno21.md) | Traer `0035218`: concurrencia | Cherry-pick. `SpotifySync` set concurrente, `NewPipeExtractor.init()` sincronizado, cachés de `SpotifyMapper` | Código | IT-31 | ✅ |
| [IT-35](IT-35-cerrar-conexiones-http.md) | Traer `bfe4bdc` sin `UpdateChecker`: cerrar conexiones HTTP | `DeezerSession`, `LosslessSource`, `SpotiflacGated` hacen `disconnect()` en `finally` | Código | IT-31 | ✅ |
| [IT-36](IT-36-playlist-canciones-repetidas.md) | La app se cierra al abrir una playlist con canciones repetidas | Clave de fila `id_posición` en `PlaylistScreen` (Spotify permite repetir canciones) | Código | — | ✅ |
| [IT-37](IT-37-cola-canciones-repetidas.md) | La cola se cierra con canciones repetidas | S19: filas por `id` + nº de aparición; tocar/arrastrar/quitar actúan sobre esa copia (`removeQueueItem(index)`) | Código | IT-36 | ✅ |
| [IT-38](IT-38-pestanas-navegacion.md) | La barra inferior resalta la pestaña equivocada y Home no vuelve al inicio | `currentTab` se actualiza al pulsar (antes solo en pantallas raíz; `restoreState` devolvía una subpantalla) | Código | — | ✅ |
| [IT-39](IT-39-crear-playlists-en-spotify.md) | Crear las playlists nuevas en Spotify | Biblioteca y "Saved in" crean en Spotify (`SpotifySync.createPlaylist`); local con aviso si falla | Código | — | ✅ (completada en IT-40) |
| [IT-40](IT-40-crear-playlists-via-spclient.md) | Crear las playlists en Spotify como el reproductor web | `createPlaylist` por spclient playlist/v2 (crear + rootlist) en vez de `me/playlists` (429); sin esperas | Código | IT-39 | ✅ |
| [IT-41](IT-41-cancion-actual-por-posicion.md) | La canción que suena se localiza por posición, no por id | S20: `CurrentSongState.positionIn` (usa `songIndex`); arregla cola, carrusel y siguiente/anterior con canciones repetidas | Código | IT-37 | ✅ |
| [IT-42](IT-42-resaltar-solo-copia-que-suena.md) | En una playlist solo se resalta la copia que suena | S21: la fila compara id + nº de copia (`playingOccurrence`) | Código | IT-41 | ✅ |
| [IT-43](IT-43-errata-marcador-clean.md) | Errata en el marcador `clean` de TrackMatcher | S14: `пensored` (п cirílica) → `censored` + 1 test | Código | IT-28 | ✅ probada |
| [IT-44](IT-44-borrar-cookie-youtube.md) | Borrar las preferencias de la cookie de YouTube sin uso | S15: fuera `KEY_YT_COOKIE` y las 3 funciones de `SettingsPref.kt` | Código | IT-30 | ✅ probada |
| [IT-45](IT-45-cerrar-response-update.md) | Cerrar el `response` de OkHttp en UpdateChecker | S17: `execute().use {}` en `fetchLatestRelease` | Código | IT-31 | ✅ probada |
| [IT-46](IT-46-provider-test-opt-in.md) | ProviderStreamTest solo bajo demanda | S11: se salta salvo con `-PproviderTests=true` | Test | IT-21 | ✅ probada |
| [IT-47](IT-47-clave-release-propia.md) | Firmar la release con una clave propia | S12: `keystore.properties` (fuera de git) o, si falta, clave debug compartida | Build | — | ✅ probada |
| [IT-48](IT-48-readme-fork.md) | README del fork | S10: bilingüe, Ko-fi de H4zh4n fuera, créditos a H4zh4n/Spotui, novedades del fork | Docs | IT-23 | ✅ revisada |
| [IT-49](IT-49-version-1-6-0.md) | Versión 1.6.0 para la primera release | `versionName` 1.6.0, `versionCode` 202610290 | Build | IT-48 | ✅ (pendiente de prueba manual) |
| [IT-50](IT-50-main-en-github.md) | `update-h4zh4n` como nuevo `main` en GitHub | Rama renombrada, `origin` por SSH, `main` sustituido (copia en `archivo/original-1.6`) | Git | IT-49 | ✅ |
| [IT-51](IT-51-release-v1-6-0.md) | Primera release en GitHub: `v1.6.0` | Tag `v1.6.0` (`42be4a4`), release *Latest* con `Spotui_v1.6.0.apk` firmada con la clave propia | Git | IT-50 | ✅ |
| [IT-52](IT-52-quitar-debug-keystore.md) | Dejar de versionar `app/debug.keystore` | S22: fuera `sharedDebug` y el `.jks` de H4zh4n; debug y el *fallback* de release usan la clave debug local | Build | IT-47 | ✅ probada |
| [IT-53](IT-53-release-github-actions.md) | Release automática con GitHub Actions | S25: tag `v*` → compila, firma, verifica y crea borrador con la APK; pasos en `docs/RELEASE.md` | CI | IT-52 | ✅ probada |
| [IT-54](IT-54-minificar-release.md) | Minificar la release con R8 | S4: R8 sin ofuscar + recursos; APK 90,6 → 73,3 MB | Build | IT-47 | ✅ probada |
| [IT-55](IT-55-r8-mlkit-traduccion.md) | Traducción y detección de idioma rotas por R8 | Regresión de IT-54: `keep` de ML Kit (factory `null` por reflexión + fusión de clases) | Build | IT-54 | ✅ probada |
| [IT-56](IT-56-podcasts-desde-searchdesktop.md) | Podcasts desde `searchDesktop` | Chip *Podcasts* vacío: REST `/search` → 429; shows/episodios del GQL, REST solo de respaldo | Código | — | ✅ probada |
| [IT-57](IT-57-episodios-reproductor-web.md) | Episodios por el reproductor web | S28 (A): episodios al reproductor web si hay Widevine (`canPlay=true` en el móvil), aunque la música siga sin él | Código | IT-56 | ❌ descartada (web no reproduce: falla `apresolve`) |
| [IT-58](IT-58-podcasts-no-disponibles.md) | Aviso *podcasts no disponibles* | S28 (B): episodio → Toast + error en el reproductor, sin buscar en YouTube; `prefetch` ignora episodios; el chip *Podcasts*, la pantalla de un show y el recuadro *Podcasts* de Search muestran el aviso | Código | IT-57 | ✅ probada |
| [IT-59](IT-59-cooldown-429-rest.md) | Respetar el `Retry-After` de los 429 del REST | S29: cooldown común (`RateLimitCooldown`); durante el límite no se llama a la red | Código | — | ✅ probada |
| [IT-60](IT-60-liked-songs-en-inicio.md) | *Liked Songs* en la cuadrícula de Inicio | Primera casilla fija de los accesos rápidos (chips *All* y *Music*) → `Routes.Liked` | Código | — | 🧪 pendiente de prueba |
| [IT-61](IT-61-like-menu-playlists.md) | Menú «Guardado en» en todos los corazones | Todo botón de like de una canción (esté o no en favoritos) abre `SavedInSheet`: casillas para Liked Songs y tus playlists, y un botón *Save* que aplica los cambios | Código | — | ⏳ pendiente de prueba manual |
| [IT-62](IT-62-version-1-6-1.md) | Versión 1.6.1 y release | `versionName` 1.6.1 / `versionCode` 202611260; tag `v1.6.1` → borrador de release por Actions | Release | IT-60, IT-61 | ✅ publicada |
| [IT-63](IT-63-actualizacion-automatica.md) | Actualizar desde la app | Descarga la APK sola en Wi-Fi con progreso e instala con `PackageInstaller`; la 1.ª vez confirma el usuario, luego (Android 12+) sin diálogo | Código | IT-62 | ✅ probada |
| [IT-64](IT-64-version-1-6-2.md) | Versión 1.6.2 y release | `versionName` 1.6.2 / `versionCode` 202611261; release con IT-63 | Release | IT-63 | ✅ publicada |
| [IT-65](IT-65-playlists-de-200-en-200.md) | Cargar playlists de 200 en 200 | Pedir 200 canciones por página (antes 100; Liked Songs, 50). | Código | IT-64 | ✅ probada |
| [IT-66](IT-66-retroceso-reinicia-cancion.md) | El botón de retroceso reinicia la canción | Si han pasado más de 3 s, *anterior* vuelve a 0:00; si no, pasa a la canción anterior. | Código | IT-65 | ✅ probada |
| [IT-67](IT-67-busqueda-youtube-mas-estricta.md) | Que la canción de YouTube sea la correcta | Corregir qué se pide al buscador y cómo se elige el resultado. | Código | IT-66 | ✅ probada |
| [IT-68](IT-68-letra-null.md) | No mostrar "null" como letra | S37: mensaje genérico si LRCLIB no trae letra | Código | IT-67 | ✅ probada |
| [IT-69](IT-69-cache-liked-songs.md) | Caché en disco de Liked Songs | Guardar Liked Songs en el móvil, mostrarlas al instante y comprobar cambios con la primera página. | Código | IT-68 | ✅ probada en parte |
| [IT-70](IT-70-cache-playlists.md) | Caché en disco de playlists | Lo mismo para las últimas 30 playlists de Spotify abiertas, comprobando el final de la lista. | Código | IT-69 | ✅ probada en parte |
| [IT-71](IT-71-atenuar-sin-conexion.md) | Atenuar canciones sin conexión | En Liked Songs y playlists, apagar el tono de lo que no puede sonar sin internet. | Código | IT-70 | ✅ probada |
| [IT-72](IT-72-letras-equivocadas.md) | Letras equivocadas | S36: letra por id, LRCLIB estricto y con caducidad, *Invalidate cache* la borra | Código | IT-71 | ✅ probada en parte |
| [IT-73](IT-73-letras-kugou-descargas.md) | Más letras: margen, KuGou y descargas | Margen 20 s, KuGou como tercera fuente y letras de las descargas completadas | Código | IT-72 | ✅ probada |
| [IT-74](IT-74-version-1-6-3.md) | Versión 1.6.3 y release | `versionName` 1.6.3 / `versionCode` 202612020; release con IT-65 a IT-73 | Release | IT-73 | ✅ publicada |
| [IT-75](IT-75-etiqueta-descargada.md) | Etiqueta en las descargadas | Icono en las canciones descargadas de las listas, también con conexión | Código | IT-74 | ✅ probada (el usuario: "parece que funciona todo") |
| [IT-76](IT-76-reportar-cancion-o-letra.md) | Reportar canción o letra | S38: botón de reporte, letra propia y Worker que recibe los reportes | Código + Worker | IT-75 | ✅ probada (el usuario: "parece que funciona todo") |
| [IT-77](IT-77-abrir-album-por-id.md) | Abrir el álbum exacto | Abrir álbumes y singles por su id de Spotify, no por el nombre | Código | IT-76 | ✅ probada (el usuario: "parece que funciona todo") |
| [IT-78](IT-78-play-artista-completo.md) | Play del artista completo | *Play* y *aleatorio* del artista ponen todas sus canciones | Código | IT-77 | ✅ probada (el usuario: "parece que funciona todo") |
| [IT-79](IT-79-remates-1-6-4.md) | Remates antes de la 1.6.4 | S40 a S43: álbum exacto desde la canción, álbumes enteros, descargas sin conexión | Código | IT-78 | ✅ probada (el usuario: "parece que funciona todo") |
| [IT-80](IT-80-version-1-6-4.md) | Versión 1.6.4 y release | `versionName` 1.6.4 / `versionCode` 202612030; release con IT-75 a IT-79 | Release | IT-79 | ✅ publicada |
| [IT-81](IT-81-limpiar-busqueda-youtube.md) | Limpiar la búsqueda en YouTube | Quitar adornos y símbolos que YouTube toma como operadores | Código | IT-80 | ⏳ compila y pasa tests, pendiente de prueba manual |
| [IT-82](IT-82-preguntar-antes-de-aplicar.md) | Preguntar antes de aplicar lo reportado | Modal al enviar; vídeo dudoso y fuente en el reporte | Código + Worker | IT-81 | ⏳ compila y pasa tests, pendiente de prueba manual |
| [IT-83](IT-83-version-1-6-5.md) | Versión 1.6.5 y release | `versionName` 1.6.5 / `versionCode` 202612031; release con IT-81 e IT-82 | Release | IT-82 | ✅ publicada |
| [IT-84](IT-84-releer-lista-al-anadir.md) | Releer Liked y playlists al añadir | Aviso de lista cambiada; las pantallas abiertas vuelven a leer | Código | IT-83 | ⏳ pendiente de prueba |
| [IT-85](IT-85-version-1-6-6.md) | Versión 1.6.6 y release | `versionName` 1.6.6 / `versionCode` 202612070; release con IT-84 | Release | IT-84 | ✅ publicada |
| [IT-86](IT-86-mantener-descargada.md) | Mantener descargada | Suscribirse a una playlist, Liked Songs o artista; al abrir la app se descargan solas las canciones nuevas | Código | IT-85 | ⏳ compila y pasa tests; pendiente de prueba manual |

#### Correspondencia fase 1 → fase 2

| Fase 1 | En la fase 2 | Motivo |
|---|---|---|
| IT-01, IT-12 (compilar y tests) | IT-18 (hecha) + IT-21 | Ahora compila y prueba el usuario en Android Studio |
| IT-02, IT-03, IT-04, IT-09, IT-10 (`UpdateChecker` duplicado) | 🚫 Ya no hacen falta | H4zh4n solo tiene un `UpdateChecker` (`data/update`) con URL configurable |
| IT-13 (aviso apunta a tu fork) | IT-22 (+ IT-23 para el enlace de Ajustes) | — |
| IT-05, IT-06, IT-07 | IT-24, IT-25 y "Actualizar README" (en el backlog, después de IT-20) | — |
| IT-08, IT-11 (PoToken) | IT-26 | El análisis de IT-08 vale como base, pero hay que comprobar las llamadas |
| IT-14, IT-15 (`TrackMatcher`) | IT-27, IT-28 | — |
| IT-16 (backup) | IT-29, IT-30 | En H4zh4n el problema es mayor y se parte en dos |
| IT-17 (elegir fuente automáticamente) | 🚫 Ya no hace falta | H4zh4n ya tiene una lista de prioridad de fuentes |

## Backlog de sugerencias (aún no son iteraciones)

Se convierten en iteración solo si el usuario lo pide. Los IDs no se renumeran: el orden lo marca *Depende de*.

| ID | Sugerencia | Estado |
|---|---|---|
| S1 | Trocear `SongPlayer.kt` | Primer trozo → IT-14. Más trozos solo si hace falta |
| S2 | Tests del matching | → IT-15 |
| S3 | Quitar `SpotifyWebPlayer` (desactivado) | Pendiente: preguntar si se piensa recuperar |
| S4 | Activar `isMinifyEnabled` | ✅ Resuelta en IT-54 |
| S5 | Subir dependencias / AGP (quita avisos de D8) | Pendiente: una dependencia por iteración |
| S6 | Cifrar credenciales | 🚫 Descartada en favor de IT-16 (ver su §5) |
| S7 | Caché de 6 h / `force` en `data/update` | Pendiente, ligada a IT-09 |
| S9 | Aviso de Home apunta a `Spotui/Spotui` | ✅ Resuelta en IT-13 (fase 1); en la fase 2 → IT-22 |
| S10 | Actualizar `README.md` para tu fork (funciones, enlaces, **créditos a H4zh4n: confirmado por el usuario en IT-23**) | ✅ Resuelta en IT-48 |
| S11 | `ProviderStreamTest` usa red: separarlo o marcarlo para que no corra por defecto | ✅ Resuelta en IT-46 (flag `-PproviderTests=true`) |
| S12 | La release se firma con `app/debug.keystore`, que está en git (contraseña `android`): ¿clave propia fuera de git? | ✅ Resuelta en IT-47 |
| S13 | **Posible bloqueo de hilos al generar el PoToken** (hallazgo de IT-26): `PoTokenGenerator.kt:40` usa `runBlocking` dentro de un `CompletableFuture.supplyAsync` (`YTPlayerUtils.kt:126`), que ocupa un hilo del `ForkJoinPool` común hasta 5 s; `potFuture.get`/`sigFuture.get` (`YTPlayerUtils.kt:143,150`) bloquean el hilo de la corrutina; y la cancelación (saltar canción) no llega al futuro. Arreglo: pasar todo a corrutinas (`suspend` + `async` + `withTimeoutOrNull`), 2 ficheros, probar bien la reproducción | Pendiente: a tratar en el futuro (decisión del usuario en IT-26) |
| S14 | Errata en el marcador `clean` (`TrackMatcher.kt:110`): `пensored` lleva una `п` cirílica, así que nunca casa con "censored" (hallazgo de IT-27) | ✅ Resuelta en IT-43 |
| S15 | `getYoutubeCookie`, `setYoutubeCookie`, `isYoutubeLoggedIn` y `KEY_YT_COOKIE` (`SettingsPref.kt:76-85`) no se usan en ningún sitio: borrarlos (hallazgo de IT-30) | ✅ Resuelta en IT-44 |
| S16 | En `ProviderStreamTest` (2026-10-28) solo YouTube Music resuelve (10/10). Amazon falla al instante con `toString(...) must not be null` (¿bug o contexto falso del test?); Qobuz da timeout; TIDAL, Deezer Mirror, SoundCloud y SpotiFLAC no encuentran ninguna canción; Deezer Direct necesita ARL. Investigar cuáles están caídos de verdad (hallazgo de IT-21) | Pendiente |
| S17 | `UpdateChecker.fetchLatestRelease` (`UpdateChecker.kt:58-59`) no cierra el `response` de OkHttp cuando no es 2xx: usar `use {}` (hallazgo de IT-31) | ✅ Resuelta en IT-45 |
| S18 | **Soulseek** como respaldo FLAC (descartado en IT-32). Si se retoma: versión reducida (opción B de IT-32): paquete `soulseek/` de `archivo/original-1.6`, desactivado por defecto, credenciales fuera del backup, interruptor en Ajustes, solo caché + bajar la siguiente canción desde `prefetch()`. Tiene sentido sobre todo si S16 confirma que los proveedores lossless están caídos | Pendiente (mejora) |
| S19 | `QueueScreen` con la misma canción dos veces se cerraba (hallazgo de IT-36) | ✅ Resuelta en IT-37 |
| S20 | La canción que suena se localiza por id (`currentSongId`): si suena la 2.ª copia de una repetida, la cola se dibuja como si sonara la 1.ª. Llevar la posición en el reproductor (hallazgo de IT-37) | ✅ Resuelta en IT-41 |
| S21 | Las listas (playlist, álbum, búsqueda…) colorean de verde todas las copias de la canción que suena: comparan por id (hallazgo de IT-41) | ✅ Resuelta en IT-42 |
| S22 | `app/debug.keystore` sigue en git (lo usan debug y el *fallback* de release): dejar de versionarlo y usar la debug key por defecto de Android (hallazgo de IT-47) | ✅ Resuelta en IT-52 |
| S23 | Añadir el Ko-fi propio del usuario al README cuando exista (hueco comentado; hallazgo de IT-48) | Pendiente |
| S24 | Cambiar las capturas del README (son de H4zh4n) por unas propias (hallazgo de IT-48) | Pendiente |
| S25 | Checklist de release (compilar, comprobar firma/versión, adjuntar `.apk`, marcar *Latest*) o automatizarla con GitHub Actions (hallazgo de IT-51: la release salió primero sin APK) | ✅ Resuelta en IT-53 |
| S26 | Release solo con ABIs ARM (`abiFilters` `arm64-v8a`, `armeabi-v7a`): `x86`/`x86_64` son de emulador, ~35 MB sin comprimir, casi todo ML Kit (hallazgo de IT-54) | Pendiente |
| S27 | Traducción con DeepL: clave del usuario en Ajustes (como Deezer); si se agota el cupo, no hay clave o no hay conexión, usar ML Kit **y avisarlo** en pantalla, igual que se indica la fuente del audio. Mandar la letra entera (no línea a línea) (hallazgo de IT-55; ideas del usuario) | Pendiente (después de podcasts) |
| S28 | Los episodios de podcast no suenan: con `webPlayerEnabled = false` (`SongPlayer.kt:189`) no van al reproductor web de Spotify (`SongPlayer.kt:510`) y caen en la búsqueda de YouTube, que pone otra cosa (puntuación 0,18–0,26). Opciones: recuperar el reproductor web para episodios (choca con S3) o no buscarlos en YouTube y avisar *no disponible* (hallazgo de IT-56) | ✅ Resuelta en IT-58 (aviso); reproducir de verdad → S31 |
| S29 | Recordar el `retryAfter` del 429 y no repetir `me/top/tracks` / `me/top/artists` hasta que caduque: ahora se reintenta cada vez que se vuelve a Inicio (hallazgo de IT-56) | ✅ Resuelta en IT-59 |
| S30 | La app va algo *lageada* en Inicio/Podcasts: medir primero (sin `Skipped frames` en el log; un GC de 20 MB, probablemente portadas) antes de tocar nada; al arrancar se piden dos veces `home`, `me/top/*` y `searchDesktop` (¿Inicio se crea dos veces?) (hallazgos de IT-56 e IT-58) | Pendiente |
| S31 | Reproducir episodios de verdad sin WebView: muchos no llevan DRM (MP3 en Anchor, Megaphone…) y Spotify da su URL directa (GQL del episodio, `audio`/`externallyHosted`); investigar si se puede pedir sin 429 y pasarla a ExoPlayer; si no hay URL, mantener el aviso de IT-58 (hallazgo de IT-57) | Pendiente (investigar) |
| S32 | No buscar letras para episodios: `LyricsApi` pide a lrclib el título del episodio y responde 503 (hallazgo de IT-57) | Pendiente |
| S33 | `HomeViewModel.fetchPodcasts()` sigue buscando podcasts al arrancar aunque el chip ya no los muestre (IT-58): quitarlo mientras no haya reproducción (hallazgo de IT-58) | Pendiente |
| S34 | Al escribir en *Search*, cada búsqueda cancelada se registra como `searchEverything failed: JobCancellationException` (el `runCatching` atrapa la cancelación): no tratarla como error (hallazgo de IT-58) | Pendiente |
| S35 | El cooldown de IT-59 no frena las peticiones REST que salen a la vez antes de recibir el primer 429 (al arrancar, 4 × `me/top/*` en 140 ms). Mejor atacarlo con S30 (Inicio carga dos veces) o pidiendo `me/top/*` una sola vez (hallazgo de IT-59) | Pendiente |
| S36 | Letras equivocadas: LRCLIB se consulta sin duración al precargar (`LyricsApi.prefetch`), acepta la letra de otro artista en la búsqueda solo por título, la clave quita lo que va tras " - " (remix y original comparten letra) y el resultado se guarda para siempre (hallazgo de IT-67) | ✅ Hecha en IT-72, pendiente de prueba |
| S37 | Con letra `null` en LRCLIB (instrumentales), `optString` devuelve el texto "null" y se muestra como letra (`LyricsApi.parse`) (hallazgo de IT-67) | ✅ Resuelta en IT-68 |
| S38 | Botón para reportar canción o letra incorrecta, con enlace correcto (YouTube, Deezer…) que llegue al desarrollador (petición del usuario, 2026-12-02): opción preferida Worker en `nonit0.dev` (sin cuenta) | En IT-76 |
| S39 | Caché en disco de Liked Songs y playlists: mostrar al instante y comprobar cambios con la primera página (petición del usuario, 2026-12-02) | Hecha en IT-69/IT-70/IT-71, pendiente de prueba |
| S40 | Guardar el id del álbum en `SongsModel` para que *Go to album* no busque por nombre (hallazgo de IT-77) | En IT-79 |
| S41 | *Show all* del artista se abre solo por nombre y con parte de la discografía: pasar el id y usar `artistReleaseIds` (hallazgo de IT-77) | En IT-79 |
| S42 | La pantalla de álbum solo muestra las 50 primeras canciones: usar `albumTracks` (hallazgo de IT-78) | En IT-79 |
| S43 | Una canción descargada con enlace de YouTube propio no suena sin conexión: el flujo alternativo tiene prioridad sobre la descarga (hallazgo de IT-76) | En IT-79 |
| S44 | *Show all* del artista con la discografía completa, si se confirma `queryArtistDiscographyAll` (hallazgo de IT-79) | Pendiente |

S3 y S5 siguen vigentes en la base H4zh4n (`SpotifyWebPlayer` sigue ahí y desactivado); S4 se resolvió en IT-54.
