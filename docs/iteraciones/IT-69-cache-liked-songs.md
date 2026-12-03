# IT-69 · Caché en disco de Liked Songs

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-68 |
| Estado | ✅ Probada en parte |

## 1. Qué hacer
Guardar Liked Songs en el móvil, mostrarlas al instante y comprobar cambios con la primera página.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): comentarios sobre la propuesta: tono apagado sin internet, repaso periódico también en playlists con menos prioridad, y acortar las 24 h: "si se puede acortar ese tiempo, adelante".

## 3. Salida esperada
Al entrar sale al instante. Añadidas: se colocan delante. Quitadas/reordenadas: relectura completa silenciosa. Repaso completo si la copia tiene más de 1 h o al deslizar hacia abajo. Un unlike desde Spotui se aplica al momento.

## 4. Cambios
`SongListCache`, `SongListMerge` (+ test), `Api.getLikedSongs`, `LikedSongsViewModel/Screen`, `SpotifySync`; `SpotifyTokenProvider` no reutiliza el token de otra cuenta

## 5. Fuera de alcance
- Álbumes, búsqueda y cola.

## 6. Sugerencias (nuevas iteraciones candidatas)
- Letras: S36.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (el usuario los pasará luego) | `8d04f7b` |
| 2026-12-03 | ✅ Probada en parte | El usuario, en el móvil: al instante y likes; falta el cambio desde Spotify y dos cuentas | |
