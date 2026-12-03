# IT-77 · Abrir el álbum exacto

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-76 |
| Estado | ✅ Probada |

## 1. Qué hacer
Abrir cada álbum o single por su id de Spotify y no buscándolo por el nombre.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Petición del usuario (2026-12-03): al pulsar un álbum o single en el perfil de un artista "a veces redirige a otros álbumes".

## 3. Salida esperada
Artista, Inicio, Búsqueda, Biblioteca y enlaces abren justo el álbum pulsado. Los nombres con `/`, `?` o `%` también.

Causa: el id se perdía y se buscaba el nombre; si no había uno igual, `pickAlbum` cogía cualquier otro álbum del artista.

## 4. Cambios
`AlbumsModel.spotifyId`, `HomeItem.Album.id`, `albumRoute(id)` (y nombre codificado), `MyNavHost`, `AlbumScreen`, `AlbumViewModel`, `Api.getAlbumSongs` y quien abre álbumes.

## 5. Fuera de alcance
- *Go to album* desde una canción: `SongsModel` no guarda el id y sigue por nombre.
- Copias sin conexión y Android Auto: siguen por nombre y artista.

## 6. Sugerencias (nuevas iteraciones candidatas)
- S40: guardar el id del álbum en `SongsModel` para *Go to album*.
- S41: *Show all* del artista se abre solo por nombre y solo con lo que trae el resumen: pasar el id y usar la discografía completa.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ⏳ Escrita | Sin compilar | `1e28303` |
| 2026-12-03 | ⏳ Compila | `:app:compileDebugKotlin` y tests de `:app` y `:spotify` en verde |  |
| 2026-12-03 | ✅ Probada | El usuario, con la 1.6.4: "parece que funciona todo" | |
