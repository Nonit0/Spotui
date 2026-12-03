# IT-80 · Versión 1.6.4 y release

| Campo | Valor |
|---|---|
| Tipo | Release |
| Depende de | IT-79 |
| Estado | ✅ Publicada |

## 1. Qué hacer
Subir la versión a `1.6.4` (`versionCode` `202612030`) y publicar la release con IT-75 a IT-79.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-03): "sube los cambios a github, genera una app y publícala con la nueva versión".

## 3. Salida esperada
Release `v1.6.4` como *Latest* con `Spotui_v1.6.4.apk` firmada con `CN=Nonit0`.

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `app/build.gradle.kts` | `versionName` 1.6.3 → 1.6.4, `versionCode` 202612020 → 202612030 |

## 5. Fuera de alcance
- Prueba manual de IT-75 a IT-79.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-03 | ✅ Publicada | Tests en verde; workflow 47083885464 en verde; APK firmada `CN=Nonit0`, versionCode 202612030; *Latest* | `b772b27` |
