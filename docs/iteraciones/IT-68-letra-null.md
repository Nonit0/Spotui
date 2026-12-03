# IT-68 · No mostrar "null" como letra

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-67 |
| Estado | ✅ Probada |

## 1. Qué hacer
Cuando LRCLIB no trae letra (instrumentales), mostrar el mensaje genérico en vez de "null" (S37).

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): "cambia por un genérico".

## 3. Salida esperada
Se ve *No lyrics found for this track*. Las entradas "null" ya guardadas en el móvil se ignoran.

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `data/api/LyricsApi.kt` | `textOrNull`: el `null` de JSON ya no cuenta como letra (ni como letra sincronizada al elegir candidato) |
| `data/preferences/LyricsCachePref.kt` | Ignora entradas cuya única línea es "null" |

## 5. Fuera de alcance
- El resto de S36 (letras equivocadas guardadas para siempre).

## 6. Sugerencias (nuevas iteraciones candidatas)
- S39: caché en disco de Liked Songs y playlists.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (el usuario los pasará luego) | `70e0618` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: instrumental sin "null" | |
