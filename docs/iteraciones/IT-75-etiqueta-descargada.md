# IT-75 · Etiqueta en las canciones descargadas

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-74 |
| Estado | ✅ Probada |

## 1. Qué hacer
Marcar en las listas las canciones descargadas, también con conexión.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-03): "añade una etiqueta sencilla para las canciones descargadas y así el user sabe cuáles tiene (en modo online, no solo offline)".

## 3. Salida esperada
Icono de descarga pequeño delante del título en Liked Songs, playlists, álbumes, artistas, búsqueda, cola e Inicio. Aparece y desaparece al descargar o borrar.

## 4. Cambios
`DownloadPref.downloadedIds` (StateFlow), `DownloadedBadge` (`AppComponents`) y las filas de canción.

## 5. Fuera de alcance
- Descargas (todas lo están) y reproductor.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Escrita | Sin compilar | `2ffdc79` |
| 2026-12-03 | ⏳ Compila | `:app:compileDebugKotlin` y tests de `:app` y `:spotify` en verde |  |
| 2026-12-03 | ✅ Probada | El usuario, con la 1.6.4: "parece que funciona todo" | |
