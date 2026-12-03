# IT-78 · Reproducir todas las canciones de un artista

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-77 |
| Estado | ✅ Probada |

## 1. Qué hacer
Que *play* y *aleatorio* del perfil de un artista pongan todas sus canciones y no solo las 10 populares.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Petición del usuario (2026-12-03): "al darle a play en el perfil de un artista solo coge las 10 canciones más populares, no todas las que tiene, es lo que debería de coger".

## 3. Salida esperada
- Empiezan las populares al momento; unos segundos después se añade el resto a la cola (lanzamientos del más nuevo al más antiguo, sin repetir las que están en single y álbum).
- En aleatorio se mezcla todo lo que queda por sonar.
- Si entretanto se pone otra cosa, no se añade nada.

## 4. Cambios
`Spotify.artistReleaseIds` (`queryArtistDiscographyAll`), `Spotify.albumTracks` (álbumes de más de 50), `Api.getArtistAllSongs`, `CurrentSongState.extendQueue`, `ArtistViewModel`, `ArtistScreen`.

## 5. Fuera de alcance
- Tocar una canción de *Popular* sigue poniendo solo las populares.

## 6. Sugerencias (nuevas iteraciones candidatas)
- La pantalla de álbum solo muestra las 50 primeras canciones: usar `albumTracks`.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Escrita | Sin compilar. El hash de `queryArtistDiscographyAll` no está comprobado: si Spotify lo rechaza, se usan los lanzamientos que trae el resumen del artista (no todos) | `3301fb5` |
| 2026-12-03 | ⏳ Compila | `:app:compileDebugKotlin` y tests de `:app` y `:spotify` en verde |  |
| 2026-12-03 | ✅ Probada | El usuario, con la 1.6.4: "parece que funciona todo" | |
