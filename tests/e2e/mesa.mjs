// Os servidores de mentira para o emulador, com uma porta de controle: POST /mesa {comando}.
import { servidor, Pasta, rar4, rar5, zip } from './servidor.mjs'; import fs from 'node:fs';
const port = Number(process.argv[2] || 8765), here = new URL('.', import.meta.url).pathname;
const pages = Array.from({ length: 60 }, (_, i) => ({ name: `pag ${i + 1}.jpg`, data: fs.readFileSync(`${here}paginas/${String(i + 1).padStart(3, '0')}.jpg`) }));
const series = {}; for (let v = 1; v <= 12; v++) series[`Série Longa ${v}.cbz`] = zip(pages.slice(0, 6));
const pasta = new Pasta('Quadrinhos', { 'Omnibus': { 'Saga Omnibus 1.cbr': rar4(pages, 6_500_000), 'Saga Omnibus 2.cbr': rar5(pages, 6_500_000, true) }, 'Séries': series, 'Avulsa pequena.cbr': rar5(pages.slice(0, 20)), 'Zine.cbz': zip(pages.slice(0, 12)) });
const s = servidor({ pasta, delay: 60 }), base = s.http.listeners('request')[0]; s.http.removeAllListeners('request');
s.http.on('request', async (req, res) => { if (req.url !== '/mesa') return base(req, res); const chunks = []; for await (const c of req) chunks.push(c); const q = JSON.parse(Buffer.concat(chunks).toString() || '{}'); let r = {};
  if (q.set) Object.assign(s, q.set); if (q.clear) { s.log.length = 0; s.sent = 0; } if (q.remote) { const email = 'leitor@example.com', row = s.rows.get(email) || { data: { v: 1, progress: {} }, revision: 0 }; Object.assign(row.data.progress, q.remote); if (q.collections) row.data.collections = q.collections; row.revision++; s.rows.set(email, row); }
  if (q.get) r = { link: pasta.link, log: s.log, sent: s.sent, solved: s.solved, shared: s.rows.get('leitor@example.com') || null, files: Object.fromEntries([...pasta.files].map(([h, f]) => [f.name, { h, size: f.parts.reduce((a, p) => a + p.n, 0) }])) };
  res.writeHead(200, { 'content-type': 'application/json' }); res.end(JSON.stringify(r)); });
s.http.listen(port, '0.0.0.0', () => console.log('mesa pronta', pasta.link));
