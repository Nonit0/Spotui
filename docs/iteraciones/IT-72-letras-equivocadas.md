# IT-72 · Letras equivocadas

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-71 |
| Estado | ✅ Probada en parte |

## 1. Qué hacer
Que no se acepten ni se guarden para siempre letras de otra canción (S36).

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): "arregla las letras, deja los test para más tarde".

## 3. Salida esperada
- Letras guardadas por id de Spotify: remix y original no comparten.
- LRCLIB solo si coinciden título, artista, versión y duración (±5 s); caduca a los 30 días (1 día si Spotify falló en vez de responder que no tiene). Una copia caducada se usa si no hay otra.
- *Invalidate cache* borra la letra y la vuelve a buscar. Las guardadas antes se descartan una vez.
- Una traducción guardada solo se usa si corresponde a esa misma letra.

## 4. Cambios
`LyricsApi`, `LyricsMatcher` (nuevo, + test), `LyricsCachePref` (V2), `TrackMatcher.hardMarkers`, `SongPlayer`, `LyricsViewModel`.

## 5. Fuera de alcance
- KuGou como tercera fuente.

## 6. Sugerencias (nuevas iteraciones candidatas)
- KuGou si faltan muchas letras.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (el usuario lo deja para más tarde) | `1f0113f` |
| 2026-12-03 | ✅ Probada en parte | El usuario, en el móvil: remix y traducción; falta una que antes salía mal | |
