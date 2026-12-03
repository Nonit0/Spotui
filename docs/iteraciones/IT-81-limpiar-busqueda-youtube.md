# IT-81 · Limpiar el texto que se busca en YouTube

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-80 |
| Estado | ⏳ Compila y pasa tests; pendiente de prueba manual |

## 1. Qué hacer
Limpiar título y artista antes de buscar. Con "-Los Gitanos-", YouTube excluía los resultados con "Los" (reporte 2).

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-03): "deberíamos cambiar eso, que limpie el título y tal y luego busque, posiblemente solucione mucho".

## 3. Salida esperada
Se quitan adornos (Remastered, feat…), comillas, paréntesis y guiones sueltos; se conservan remix/live y nombres como JAY-Z o P!nk.

## 4. Cambios
`TrackMatcher.cleanSearchText` y `searchText`, `SongPlayer.resolveVideoCandidates`, `TrackMatcherTest` (+3).

## 5. Fuera de alcance
- Las elecciones ya guardadas en el móvil no se recalculan: *Invalidate cache* en la canción.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Hecha | Tests en verde (22 en `TrackMatcherTest`); por HTTP, la búsqueda limpia da la canción del reporte la primera | `2e76652` |
