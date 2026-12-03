# IT-66 · El botón de retroceso reinicia la canción

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-65 |
| Estado | ✅ Probada |

## 1. Qué hacer
Si han pasado más de 3 s, *anterior* vuelve a 0:00; si no, pasa a la canción anterior.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): «el botón de retroceso, antes de cambiar a la canción anterior, restablece la actual al 0:00».

## 3. Salida esperada
Vale para el botón del reproductor, la notificación, los auriculares y Android Auto. El gesto de deslizar (portada y mini reproductor) sigue cambiando de canción.

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `di/SongPlayer.kt` | `restartIfPlayed()`; `previous()` la usa |
| `ui/screens/PlayerScreen.kt` | El botón la usa |

## 5. Fuera de alcance
- —

## 6. Sugerencias (nuevas iteraciones candidatas)
- —

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (Gradle necesita permiso) | `8f1dddd` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: botón, notificación y portada | |
