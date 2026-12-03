# spotui-reports

Worker que recibe los reportes de canciones y letras incorrectas (IT-76). Solo escribe: no hay forma pública de leerlos.
No guarda la IP ni nada del usuario.

```bash
# Primera vez: crear la base (copiar el id en wrangler.jsonc) y la tabla
wrangler d1 create spotui-reports
wrangler d1 execute spotui-reports --remote --file schema.sql
nonit0 deploy .

# Ver los pendientes y marcar uno como hecho
wrangler d1 execute spotui-reports --remote --command "SELECT id, created_at, kind, title, artist, wrong_video, source, link, note FROM reports WHERE done = 0"
wrangler d1 execute spotui-reports --remote --command "SELECT lyrics FROM reports WHERE id = 1"
wrangler d1 execute spotui-reports --remote --command "UPDATE reports SET done = 1 WHERE id = 1"
```
