# IT-71 · Atenuar canciones sin conexión

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-70 |
| Estado | ✅ Probada |

## 1. Qué hacer
En Liked Songs y playlists, apagar el tono de lo que no puede sonar sin internet.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): comentarios sobre la propuesta: tono apagado sin internet, repaso periódico también en playlists con menos prioridad, y acortar las 24 h: "si se puede acortar ese tiempo, adelante".

## 3. Salida esperada
Sin red, lo no descargado se ve al 40 % y al tocarlo avisa; la cola, el play y el aleatorio usan solo lo descargado. Al volver la red, todo normal.

## 4. Cambios
`util/NetworkStatus.kt`, `LikedSongsScreen`, `PlaylistScreen`

## 5. Fuera de alcance
- Álbumes, búsqueda y cola.

## 6. Sugerencias (nuevas iteraciones candidatas)
- Letras: S36.

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Sin compilar ni pasar tests (el usuario los pasará luego) | `62faa9f` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: apagadas, cola y vuelta de conexión | |
