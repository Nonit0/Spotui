# IT-84 · Releer Liked y playlists al añadir una canción

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-83 |
| Estado | ⏳ Compila y pasa tests; pendiente de prueba manual |

## 1. Qué hacer
Al añadir una canción a Liked Songs o a una playlist, la lista no se actualizaba: la pantalla solo leía la lista al crearse (y tiraba de la copia en disco), y un *like* nuevo no avisaba a nadie.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-04): "si añado una canción a una playlist, ya sea liked song o cualquier otra, debe hacer un nuevo get porque si no tira de room y no se actualiza y no sale".

## 3. Salida esperada
- `SongListCache.changes` avisa del id de la lista que el usuario cambió en la app.
- *Like*: cuando Spotify confirma el guardado, se avisa a Liked Songs, que vuelve a pedir la primera página y añade la canción arriba.
- Playlist de Spotify: tras añadir (ya se marcaba para lectura completa) o quitar, se avisa.
- Playlist local: se avisa al añadir.
- `LikedSongsViewModel` y `PlaylistViewModel` escuchan el aviso y vuelven a leer su lista si está abierta o en la pila (salvo durante un *pull to refresh*). Si la pantalla no existe, se lee al abrirla, como antes.

## 4. Cambios
`SongListCache` (`changes`, `notifyChanged`; `removeTrack` y `markStale` avisan), `SpotifySync.setTrackSaved`/`setSaved` (`onSynced`), `LocalPlaylistPref.addSongToPlaylist`, `LikedSongsViewModel`, `PlaylistViewModel`.

## 5. Fuera de alcance
- Si Spotify tarda en reflejar el *like*, la primera página puede no traerlo aún; al volver a abrir Liked se comprueba otra vez.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-04 | ⏳ Hecha | Compila; tests en verde (2026-12-07) | `f143be9` |
