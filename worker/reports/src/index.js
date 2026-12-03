// Receives the reports of wrong songs / lyrics sent by Spotui. Write-only: there is no
// public way to read them (see README.md).
const MAX_BODY = 96 * 1024;
const MAX_ROWS = 20000;

const text = (value, max) => (typeof value === "string" ? value.trim().slice(0, max) : "");
const reply = (status, body) => Response.json(body, { status });

export default {
  async fetch(request, env) {
    if (new URL(request.url).pathname !== "/report") return reply(404, { error: "not found" });
    if (request.method !== "POST") return reply(405, { error: "POST only" });

    const ip = request.headers.get("cf-connecting-ip") ?? "unknown";
    const { success } = await env.LIMITER.limit({ key: ip });
    if (!success) return reply(429, { error: "too many reports" });

    const raw = await readLimited(request);
    if (raw === null) return reply(413, { error: "too large" });
    let r;
    try {
      r = JSON.parse(raw);
    } catch {
      return reply(400, { error: "bad json" });
    }
    if (r === null || typeof r !== "object") return reply(400, { error: "bad report" });

    const kind = text(r.kind, 10);
    const title = text(r.title, 300);
    const artist = text(r.artist, 300);
    const link = text(r.link, 500);
    const spotifyId = text(r.spotifyId, 22);
    const wrongVideo = text(r.wrongVideo, 11);
    if (kind !== "song" && kind !== "lyrics") return reply(400, { error: "bad kind" });
    if (!title || !artist) return reply(400, { error: "missing song" });
    if (spotifyId && !/^[A-Za-z0-9]{22}$/.test(spotifyId)) return reply(400, { error: "bad spotifyId" });
    if (wrongVideo && !/^[\w-]{11}$/.test(wrongVideo)) return reply(400, { error: "bad video" });
    if (link && !/^(https:\/\/\S+|[\w-]{11})$/.test(link)) return reply(400, { error: "bad link" });

    const { results } = await env.DB.prepare("SELECT COALESCE(MAX(id), 0) AS n FROM reports").all();
    if (results[0].n >= MAX_ROWS) return reply(503, { error: "full" });

    await env.DB.prepare(
      `INSERT INTO reports (kind, title, artist, spotify_id, duration_ms, wrong_video, link, lyrics, note, app, source)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    ).bind(
      kind, title, artist, spotifyId,
      Number.isInteger(r.durationMs) ? r.durationMs : 0,
      wrongVideo, link, text(r.lyrics, 20000), text(r.note, 500), text(r.app, 20), text(r.source, 40),
    ).run();
    return reply(201, { ok: true });
  },
};

// Stops reading as soon as the limit is passed, whatever Content-Length says.
async function readLimited(request) {
  if (!request.body) return "";
  const decoder = new TextDecoder();
  let size = 0;
  let out = "";
  for await (const chunk of request.body) {
    size += chunk.byteLength;
    if (size > MAX_BODY) return null;
    out += decoder.decode(chunk, { stream: true });
  }
  return out + decoder.decode();
}
