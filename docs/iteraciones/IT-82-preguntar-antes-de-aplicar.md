# IT-82 · Preguntar antes de aplicar lo reportado

| Campo | Valor |
|---|---|
| Tipo | Código + Worker |
| Depende de | IT-81 |
| Estado | ⏳ Compila y pasa tests; pendiente de prueba manual |

## 1. Qué hacer
Al enviar un reporte con enlace de YouTube o letra propia, preguntar si se usa también en el móvil. Añadir al reporte el vídeo dudoso y la fuente del audio.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-03): "debería preguntar en un modal si quieres aplicarla o no".

## 3. Salida esperada
*Use and send* / *Only send*. Sin envío, el botón *Use on this phone* aplica directamente.

## 4. Cambios
`ReportSheet`, `ReportApi`, `SongPlayer.matchedVideoId` y `sourceOf`, Worker y columna `source`.

## 5. Fuera de alcance
- Las elecciones ya guardadas en el móvil no se recalculan: *Invalidate cache* en la canción.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Hecha | Tests en verde; Worker desplegado y comprobado; reportes 1 y 2 marcados como hechos | `3e6e351` |
