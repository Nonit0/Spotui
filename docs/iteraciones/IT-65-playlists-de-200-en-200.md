# IT-65 · Cargar playlists de 200 en 200

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-64 |
| Estado | ✅ Probada |

## 1. Qué hacer
Pedir 200 canciones por página (antes 100; Liked Songs, 50).

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): «al obtener las canciones de una playlist, hagámoslo de 200 en 200, si no tardan mucho».

## 3. Salida esperada
Una playlist larga hace la mitad de peticiones. Si Spotify rechaza el tamaño, se vuelve a 100/50 solo; si devuelve menos de lo pedido, no se pierde ni repite ninguna canción.

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `data/api/Api.kt` | Páginas de 200 con respaldo; la carga inversa (más nuevas primero) rellena los huecos |
| `Spotify.kt`, `SpotifyPaging.kt` | `rawCount`/`consumed`: el avance cuenta también los elementos que no se pudieron leer (antes se repetían canciones) |

## 5. Fuera de alcance
- Sin comprobar con sesión real si Spotify entrega 200 de golpe

## 6. Sugerencias (nuevas iteraciones candidatas)
- —

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (Gradle necesita permiso) | `6e794e4` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: playlist de más de 200 completa | |
