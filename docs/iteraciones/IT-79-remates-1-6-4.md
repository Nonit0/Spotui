# IT-79 · Remates antes de la 1.6.4

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-78 |
| Estado | ✅ Probada |

## 1. Qué hacer
Cerrar lo que IT-76 a IT-78 dejaban a medias (S40 a S43).

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-03): "sube los cambios a github, genera una app y publícala con la nueva versión, si falta algo arréglalo".

## 3. Salida esperada
- S40: *Go to album* abre el álbum exacto (id visto en la sesión o pedido a Spotify; si no hay, por nombre).
- S41: *Show all* del artista se abre por id.
- S42: los álbumes de más de 50 canciones salen enteros.
- S43: una descargada con enlace propio de YouTube suena sin conexión (la descarga).

## 4. Cambios
`SongPlayer`, `NetworkStatus`, `Api`, `PlayerViewModel`, `SongOptionsSheet`, `PlayerScreen`, `ArtistScreen`, `Routes`, `MyNavHost`.

## 5. Fuera de alcance
- *Show all* sigue con los lanzamientos que trae el resumen.

## 6. Sugerencias (nuevas iteraciones candidatas)
- S44: *Show all* con la discografía completa, cuando se confirme que `queryArtistDiscographyAll` funciona (IT-78).

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Compila | `:app:compileDebugKotlin` en verde | `e1f0c70` |
| 2026-12-03 | ✅ Probada | El usuario, con la 1.6.4: "parece que funciona todo" | |
