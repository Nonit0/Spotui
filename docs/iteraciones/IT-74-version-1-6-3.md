# IT-74 · Versión 1.6.3 y release

| Campo | Valor |
|---|---|
| Tipo | Release |
| Depende de | IT-73 |
| Estado | ✅ Publicada |

## 1. Qué hacer
Subir la versión a `1.6.3` (`versionCode` `202612020`) y publicar la release con IT-65 a IT-73.

## 2. Preguntar al usuario (antes de empezar)
- [x] ¿Confirmas que hago exactamente esto?

> Respuesta del usuario (2026-12-02): "súbelo a github a ver si sirve la autoupdate" (antes de la prueba manual de IT-65 a IT-73).

## 3. Salida esperada
Release `v1.6.3` como *Latest* con `Spotui_v1.6.3.apk` firmada con `CN=Nonit0`; un móvil con la 1.6.2 se actualiza desde la app (prueba real de IT-63).

## 4. Cambios

| Fichero | Cambio |
|---|---|
| `app/build.gradle.kts` | `versionName` 1.6.2 → 1.6.3, `versionCode` 202611261 → 202612020 |

## 5. Fuera de alcance
- Prueba manual de IT-65 a IT-73.

## 6. Sugerencias (nuevas iteraciones candidatas)
-

## 7. Registro
| Fecha | Estado | Resultado real | Commit |
|---|---|---|---|
| 2026-12-02 | ✅ Publicada | Tests en verde; workflow 46975832930 en verde; `Spotui_v1.6.3.apk` firmada `CN=Nonit0`, versionCode 202612020; publicada como *Latest*. Falta probar la actualización desde la app (IT-63) | `b1c31e5` |
