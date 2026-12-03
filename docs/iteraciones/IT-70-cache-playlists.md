# IT-70 · Caché en disco de playlists

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-69 |
| Estado | ✅ Probada en parte |

## 1. Qué hacer
Lo mismo para las últimas 30 playlists de Spotify abiertas, comprobando el final de la lista.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): comentarios sobre la propuesta: tono apagado sin internet, repaso periódico también en playlists con menos prioridad, y acortar las 24 h: "si se puede acortar ese tiempo, adelante".

## 3. Salida esperada
Repaso completo cada 6 h al abrirla, sin prisa (400 ms entre páginas), o al deslizar hacia abajo. Añadir o quitar desde Spotui actualiza la copia.

## 4. Cambios
`Api.getPlaylistSongs`, `PlaylistViewModel/Screen`, `SpotifySync`

## 5. Fuera de alcance
- Álbumes, búsqueda y cola.

## 6. Sugerencias (nuevas iteraciones candidatas)
- Letras: S36.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (el usuario los pasará luego) | `b6ded05` |
| 2026-12-03 | ✅ Probada en parte | El usuario, en el móvil: al instante y añadir; falta el cambio desde Spotify y dos cuentas | |
