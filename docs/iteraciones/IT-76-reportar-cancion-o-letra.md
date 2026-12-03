# IT-76 · Reportar canción o letra incorrecta, y poner la propia

| Campo | Valor |
|---|---|
| Tipo | Código + Worker |
| Depende de | IT-75 |
| Estado | ✅ Probada |

## 1. Qué hacer
S38: botón para reportar que la canción o la letra no es la correcta y, si se quiere, poner la buena.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?
- [x] ¿Despliego el Worker público `spotui-reports.nonit0.dev` (gratis)?

> Respuesta del usuario (2026-12-03): "hay que añadir un botón de reporte por si la canción que suena no es la correcta, lo mismo para las lyrics y si quieres añadir tú tanto canción como lyrics".

## 3. Salida esperada
- *Report a problem* en el menú de la canción y del reproductor; bandera en las letras.
- Canción: enlace opcional. Si es de YouTube se usa ya en el móvil (flujo alternativo).
- Letra: texto propio (normal o LRC), se usa ya en el móvil, no caduca y se puede quitar.
- Enviar al desarrollador es opcional y anónimo. Sin conexión se guarda y se reintenta al abrir la app.

## 4. Cambios
`ReportSheet`, `ReportApi`, `CustomLyricsPref` (nuevos), `LyricsApi`, `SongOptionsSheet`, `PlayerScreen`, `LyricsScreen`, `MyApplication`, `worker/reports` (Worker + D1, 5 reportes por minuto e IP, sin guardar la IP).

## 5. Fuera de alcance
- Que la app descargue correcciones aprobadas para todos.

## 6. Sugerencias (nuevas iteraciones candidatas)
- El flujo alternativo tiene prioridad sobre la descarga: una descargada con enlace de YouTube no suena sin conexión (ya era así).

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Escrita | Worker probado en local (201, 400, 413 y 429); app sin compilar | `bc31520` |
| 2026-12-03 | ⏳ Compila | `:app:compileDebugKotlin` y tests de `:app` y `:spotify` en verde | `f50fdc4` (reintentos espaciados) |
| 2026-12-03 | ✅ Worker desplegado | `spotui-reports.nonit0.dev`, con el visto bueno del usuario; reporte de prueba recibido y borrado | `f7a32c5` |
| 2026-12-03 | ✅ Probada | El usuario, con la 1.6.4: "parece que funciona todo" | |
