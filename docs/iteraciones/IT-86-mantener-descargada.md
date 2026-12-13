# IT-86 · Mantener descargada

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-85 |
| Estado | ⏳ Compila y pasa tests; pendiente de prueba manual |

## 1. Qué hacer
El usuario se suscribe a una playlist, a Liked Songs o a un artista. Cada vez que abre la app se descargan solas las canciones nuevas que aún no estén descargadas.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Encargo de Nono (2026-12-13, por Telegram vía Hermes): playlists (y Liked Songs si encaja) y artistas (lanzamientos nuevos); toggle «Mantener descargada» en la pantalla de playlist y de artista; lista de suscripciones donde quitarlas; sincronizar al abrir la app y con un botón «sincronizar ahora»; sin duplicados, sin bloquear el arranque y respetando el límite de descargas en paralelo; sin tocar la release.

## 3. Salida esperada
- Interruptor **Keep downloaded** en Playlist (no en las locales), Liked Songs y Artista.
- Pastilla **Keep downloaded · N** en *Downloaded*: abre la lista de suscripciones (quitar con ✕) y el botón **Sync now**.
- Al abrir la app, 30 s después y como mucho cada 30 min, se lee cada suscripción y se encola lo que falta. Solo en redes sin tarifa (Wi-Fi); *Sync now* y activar el interruptor funcionan con cualquier red.
- Playlist y Liked: las canciones de la lista que no estén descargadas. Al activarla, se descarga toda la lista (como el botón de descargar).
- Artista: al suscribirse se guardan los lanzamientos que ya existen (sin bajar la discografía) y solo se descargan los que aparezcan después. Una canción que ya está descargada con el mismo título y artista (el single y luego el álbum) no se repite.
- Una canción que falla 3 veces no se reintenta sola; *Sync now* le da otra oportunidad.

## 4. Cambios
- `KeepDownloadedPlanner` (reglas puras, 10 tests), `KeepDownloadedPref` (suscripciones en SharedPreferences `KeepDownloaded`), `KeepDownloadedSync` (lectura y encolado, `Mutex` para no solaparse).
- `SongPlayer`: **límite real de 3 descargas a la vez** (`Semaphore`; hasta ahora `downloadAll` lanzaba todas a la vez) y parámetro `silent` (sin toast de error en el sync automático).
- `Api`: `getArtistReleaseIds` y `getArtistReleaseSongs` (solo los lanzamientos nuevos).
- `MainActivity.onStart` llama a `syncOnOpen`. UI: `KeepDownloadedRow`/`KeepDownloadedSheet` y su uso en `PlaylistScreen`, `LikedSongsScreen`, `ArtistScreen` y `DownloadsScreen`.

## 5. Fuera de alcance
- Si una canción de un lanzamiento nuevo falla al bajarse, el lanzamiento ya consta como visto: se reintenta a mano (no hay lista de pendientes por artista).
- Los textos están en inglés, como el resto de la app.
- Las suscripciones no entran en la copia de seguridad de ajustes.
- Sin `WorkManager`: solo se sincroniza con la app abierta.

## 6. Sugerencias (nuevas iteraciones candidatas)
- Ajuste «solo con Wi-Fi» para el sync (hoy es fijo en el automático).
- Reintentar los lanzamientos de artista que fallaron.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-13 | ⏳ Hecha | Compila; 62 tests en verde (10 nuevos); `lintDebug` falla ya en la base (191 errores previos), sin avisos en los ficheros tocados | — |
