# IT-73 · Más letras: margen, KuGou y descargas

| Campo | Valor |
|---|---|
| Tipo | Código |
| Depende de | IT-72 |
| Estado | ✅ Probada |

## 1. Qué hacer
Ampliar el margen de duración, añadir KuGou y completar las letras de las canciones descargadas.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): "ponle mínimo 15-30 segundos", "añádela por si acaso", "¿podemos guardar las letras de las descargadas o es un lío?".

## 3. Salida esperada
- Margen de 20 s. Orden: Spotify → LRCLIB → KuGou (mismas exigencias de título, artista y versión).
- 20 s después de abrir la app, con red, se buscan las letras que falten a las descargas (máx. 60 por arranque; si no hay, se reintenta a los 7 días).

## 4. Cambios
`LyricsMatcher` (+ test), `KuGouLyricsProvider` (reescrito: el endpoint anterior no devuelve nada), `LyricsApi`, `MyApplication`.

## 5. Fuera de alcance
- `LrcLibLyricsProvider` sigue sin usarse.

## 6. Sugerencias (nuevas iteraciones candidatas)
- Borrar `LrcLibLyricsProvider` (código muerto).

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ⏳ Escrita | Flujo de KuGou comprobado por HTTP (3 de 4 canciones); sin compilar ni pasar tests: el usuario lo hará al cambiar de PC | `e8f93d9` |
| 2026-12-03 | ✅ Probada | El usuario, en el móvil: letras de descargas sin conexión | |
