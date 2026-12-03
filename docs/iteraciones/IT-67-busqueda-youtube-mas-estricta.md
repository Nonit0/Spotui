# IT-67 · Que la canción de YouTube sea la correcta

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-66 |
| Estado | ✅ Probada |

## 1. Qué hacer
Corregir qué se pide al buscador y cómo se elige el resultado.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): «algunas canciones no coinciden con las que trae de YouTube, revisa cómo las busca por dentro».

## 3. Salida esperada
Suena la canción pedida; si nada se le parece, se prueba con vídeos y, si tampoco, se dice que no se encuentra.

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `di/SongPlayer.kt` | Se busca "título artistas" sin la palabra `explicit`; si no hay coincidencia, una segunda búsqueda con el título limpio y el artista principal. Las elecciones dudosas no se guardan en disco |
| `di/TrackMatcher.kt` | Límite de diferencia de duración; título con más peso; `explicit` ya no gana a la canción correcta; penaliza el original si se pide remix/directo; no rechaza temas de álbumes en directo; compara sin "Remastered/Official Video"; basta el artista principal |
| `ResolvedVideoCachePref.kt` | Caché nueva (v2), y *Invalidate cache* borra de verdad la elección (usaba una clave equivocada) |
| `TrackMatcherTest.kt` | Casos nuevos; el de `explicit` ya no depende de 65 s de diferencia |

## 5. Fuera de alcance
- Los streams ya resueltos pueden durar unas 6 h más (URL en caché) y las descargas no cambian

## 6. Sugerencias (nuevas iteraciones candidatas)
- Ver S36–S38.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (Gradle necesita permiso) | `886f5f0` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: "parece que todo ok" | |
