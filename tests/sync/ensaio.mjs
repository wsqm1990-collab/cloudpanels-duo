// Ensaio: de um lado o código REAL de sincronização do CloudPanels (cloud-sync.js e store.js);
// do outro, a classe Sync feita para o Tab 3. No meio, um servidor de mentira com as regras do real.
import http from 'node:http'; import { spawn } from 'node:child_process'; import readline from 'node:readline'; import assert from 'node:assert/strict'; import { pathToFileURL } from 'node:url';
const [cp2, classes] = process.argv.slice(2);
const { createCloudSync, syncReadingPositions } = await import(pathToFileURL(cp2 + '/src/cloud-sync.js'));
const { LibraryStore } = await import(pathToFileURL(cp2 + '/src/store.js'));
const KEY = 'sb_publishable_test', EMAIL = 'leitor@example.com', PASS = 'senha de teste';
const access = new Map(), refresh = new Map(), rows = new Map(); let serial = 0, bytes = 0, calls = [], beforePatch = null, ahead = 0;
const server = http.createServer(async (req, res) => {
  res.setHeader('Date', new Date(Date.now() + ahead).toUTCString()); const chunks = []; for await (const c of req) chunks.push(c); const text = Buffer.concat(chunks).toString(), url = new URL(req.url, 'http://x'), body = text ? JSON.parse(text) : undefined;
  const json = (v, s = 200, inPieces = false) => { const t = JSON.stringify(v); bytes += t.length + text.length; if (inPieces) { res.writeHead(s, { 'content-type': 'application/json' }); for (let i = 0; i < t.length; i += 5000) res.write(t.slice(i, i + 5000)); res.end(); } else { res.writeHead(s, { 'content-type': 'application/json', 'content-length': Buffer.byteLength(t) }); res.end(t); } };
  calls.push(`${req.method} ${url.pathname}${url.search}`); assert.equal(req.headers.apikey, KEY);
  const issue = email => { serial++; access.set(`at-${serial}`, email); refresh.set(`rt-${serial}`, email); return { access_token: `at-${serial}`, refresh_token: `rt-${serial}`, expires_in: 3600, user: { id: 'u1', email } }; };
  if (url.pathname === '/auth/v1/token') {
    if (url.searchParams.get('grant_type') === 'password') return body.email === EMAIL && body.password === PASS ? json(issue(EMAIL)) : json({ error: 'invalid_grant', error_description: 'Invalid login credentials' }, 400);
    const email = refresh.get(body.refresh_token); if (!email) return json({ error: 'invalid_grant' }, 400); refresh.delete(body.refresh_token); return json(issue(email));
  }
  const email = access.get(String(req.headers.authorization || '').replace('Bearer ', '')); if (!email) return json({ message: 'JWT expired' }, 401);
  const row = rows.get(email), only = url.searchParams.get('select');
  if (req.method === 'GET') return json(row ? [only === 'revision' ? { revision: row.revision } : { data: row.data, revision: row.revision }] : [], 200, true);
  if (req.method === 'POST') { if (row) return json({ message: 'duplicate key' }, 409); rows.set(email, { data: body.data, revision: 1 }); return json([{ revision: 1 }], 201); }
  if (req.method === 'PATCH') { if (beforePatch) { const f = beforePatch; beforePatch = null; await f(); } const now = rows.get(email); if (!now || now.revision !== Number(url.searchParams.get('revision').replace('eq.', ''))) return json([]); assert.equal(req.headers.prefer, 'return=representation'); rows.set(email, { data: body.data, revision: body.revision }); return json([{ revision: body.revision }]); }
  json({}, 404);
}).listen(0, '127.0.0.1'); await new Promise(r => server.once('listening', r)); const port = server.address().port;
const memory = () => { const d = new Map(); return { getItem: k => d.get(k) ?? null, setItem: (k, v) => d.set(k, String(v)), removeItem: k => d.delete(k) }; };
const comic = (id, name, size) => ({ id, name, size, path: 'Comics/' + name, source: 'mega', format: 'cbr' });
const ipad = new LibraryStore({ storage: memory() }), cloud = createCloudSync({ url: `http://127.0.0.1:${port}`, key: KEY, storage: memory() }), seen = { revision: null, data: null, skipped: null };
const syncIpad = (changes = true) => syncReadingPositions({ cloud, store: ipad, seen, changes });
const child = spawn('java', ['-cp', classes, 'os.cloudpanels.reader.Tab3', String(port), KEY], { stdio: ['pipe', 'pipe', 'ignore'] }), answers = readline.createInterface({ input: child.stdout })[Symbol.asyncIterator]();
const tab = async (...c) => { child.stdin.write(c.join('\t') + '\n'); return (await answers.next()).value; };
const shared = () => rows.get(EMAIL).data; let n = 0; const ok = what => console.log(`ok ${++n} - ${what}`);

const A = ['Saga – Edição Especial #1 (2024).cbr', 431_000_000], B = ['Batman 002.cbr', 512_345_678], C = ['Só no iPad.cbr', 450_000_001], D = ['Só no tablet.cbz', 88_000_000];
ipad.upsertComics([comic('mega:AAAAAAAA', ...A), comic('mega:BBBBBBBB', ...B), comic('mega:CCCCCCCC', ...C)]);
await cloud.signIn(EMAIL, PASS); assert.equal(await tab('login', EMAIL, 'errada'), 'FAIL\tLOGIN'); assert.equal(await tab('session'), '-'); assert.equal(await tab('login', EMAIL, PASS), 'ok'); ok('senha errada é recusada; certa entra, e só a sessão fica guardada');
await tab('add', 'mega:AAAAAAAA', ...A); await tab('add', 'local:copia-b', ...B); await tab('add', 'local:tablet', ...D);
ipad.setProgress('mega:AAAAAAAA', { page: 39, panel: 2, pageCount: 160, status: 'reading' }); ipad.setProgress('mega:BBBBBBBB', { page: 5, pageCount: 200, status: 'reading' }); ipad.setProgress('mega:CCCCCCCC', { page: 9, pageCount: 90, status: 'reading' });
const col = ipad.createCollection('Ordem de leitura – teste'); ipad.setCollectionComics(col.id, ['mega:BBBBBBBB', 'mega:AAAAAAAA', 'mega:CCCCCCCC']); await syncIpad();
assert.match(await tab('sync', '0'), /^2\t0\t/); assert.match(await tab('show', 'mega:AAAAAAAA'), /^39\t160\treading/); ok('parou na página 40 no iPad: o Tab 3 fica na página 40');
assert.match(await tab('show', 'local:copia-b'), /^5\t200\treading/); ok('a cópia salva no tablet é reconhecida pelo nome e tamanho do arquivo');
{ const vistas = Object.values(JSON.parse(await tab('collections'))); assert.equal(vistas[0].name, 'Ordem de leitura – teste'); assert.deepEqual(vistas[0].comics.map(c => c.id), ['mega:BBBBBBBB', 'mega:AAAAAAAA', 'mega:CCCCCCCC']); ok('as coleções do iPad chegam ao tablet na mesma ordem'); }
const before = JSON.stringify(shared().collections); await tab('read', 'mega:AAAAAAAA', 57, 160, 'reading'); await tab('read', 'local:tablet', 3, 24, 'reading'); assert.match(await tab('sync', '1'), /^0\t2\t/); await syncIpad(false);
assert.equal(ipad.state.progress['mega:AAAAAAAA'].page, 57); ok('leu até a página 58 no Tab 3: o iPad vai para a página 58');
assert.deepEqual(shared().collections, JSON.parse(before)); assert.equal(shared().progress['mega:CCCCCCCC'].page, 9); assert.equal(ipad.state.collections[0].comicIds.length, 3); ok('coleções e HQs que o tablet não tem continuam intactas');
await tab('read', 'local:copia-b', 199, 200, 'finished'); await tab('sync', '1'); await syncIpad(false); assert.equal(ipad.state.progress['mega:BBBBBBBB'].status, 'finished'); assert.equal(Object.keys(shared().progress).filter(k => shared().progress[k].name === B[0]).length, 1); ok('terminou no Tab 3: aparece como lida no iPad, sem duplicar');
ipad.markUnread('mega:BBBBBBBB'); await syncIpad(); await tab('sync', '0'); assert.match(await tab('show', 'local:copia-b'), /^0\t200\tunread/); ok('marcou como não lida no iPad: o Tab 3 acompanha');
await tab('read', 'mega:AAAAAAAA', 70, 160, 'reading'); beforePatch = async () => { ipad.setProgress('mega:CCCCCCCC', { page: 31, pageCount: 90, status: 'reading' }); await syncIpad(); }; await tab('sync', '1'); await syncIpad(false);
assert.equal(ipad.state.progress['mega:AAAAAAAA'].page, 70); assert.equal(shared().progress['mega:CCCCCCCC'].page, 31); ok('os dois salvando no mesmo instante: nada se perde');
bytes = 0; calls = []; assert.match(await tab('sync', '0'), /^0\t0\t/); assert.equal(calls.length, 1); ok(`sem novidade, conferir custa ${bytes} bytes`);
await tab('read', 'mega:AAAAAAAA', 71, 160, 'reading'); ipad.setProgress('mega:AAAAAAAA', { page: 90, pageCount: 160, status: 'reading', updatedAt: new Date(Date.now() + 1000).toISOString() }); await syncIpad(); assert.match(await tab('sync', '0', 'mega:AAAAAAAA'), /^0\t/); assert.match(await tab('show', 'mega:AAAAAAAA'), /^71\t/); ok('a HQ aberta no tablet não pula de página sozinha');
assert.match(await tab('sync', '0', 'mega:AAAAAAAA'), /^0\t0\t\d+\t90$/); assert.match(await tab('sync', '0'), /^1\t0\t\d+\t-$/); assert.match(await tab('show', 'mega:AAAAAAAA'), /^90\t/); ok('mas o app sabe em que página o iPad está, e vai para ela quando a HQ é fechada');
{ const antes = JSON.stringify(shared()); await new Promise(r => setTimeout(r, 1200)); await tab('read', 'mega:AAAAAAAA', 12, 160, 'reading'); assert.match(await tab('sync', '1', '-', 'receber'), /^0\t0\t/); assert.equal(JSON.stringify(shared()), antes); ok('em “só receber”, nada do tablet vai para a conta');
  const guardada = JSON.parse(await tab('first')); assert.equal(guardada.progress['mega:AAAAAAAA'].page, 39); assert.ok(guardada.collections); ok('antes de gravar pela primeira vez, a lista do iPad é guardada inteira no tablet'); }
const DIAS = 3 * 86400000; ahead = DIAS; const futuro = ms => new Date(Date.now() + DIAS + ms).toISOString();
ipad.setProgress('mega:AAAAAAAA', { page: 100, pageCount: 160, status: 'reading', updatedAt: futuro(1500) }); await syncIpad(); await tab('sync', '0'); assert.match(await tab('show', 'mega:AAAAAAAA'), /^100\t/); await new Promise(r => setTimeout(r, 2500));
await tab('read', 'mega:AAAAAAAA', 101, 160, 'reading'); await tab('sync', '1'); await syncIpad(false); assert.equal(ipad.state.progress['mega:AAAAAAAA'].page, 101); assert.ok(Math.abs(Date.parse(shared().progress['mega:AAAAAAAA'].updatedAt) - Date.now() - DIAS) < 5000); ok('relógio do tablet 3 dias atrasado: a leitura mais nova continua valendo'); ahead = 0;
refresh.clear(); access.clear(); assert.equal(await tab('sync', '1'), 'FAIL\tSIGNED_OUT'); ok('sessão vencida: avisa e pede para entrar de novo');
// Biblioteca grande
await tab('login', EMAIL, PASS); await cloud.signIn(EMAIL, PASS); const many = Array.from({ length: 3000 }, (_, i) => comic('mega:' + String(i).padStart(8, '0'), `Uma série com nome comprido, volume ${i % 40} #${i} (2019) (Digital).cbr`, 400_000_000 + i)); ipad.upsertComics(many); many.forEach((c, i) => { ipad.state.progress[c.id] = { page: 20, panel: 0, pageCount: 180, overview: false, status: i % 3 ? 'finished' : 'reading', updatedAt: new Date(Date.UTC(2026, 9, 1) + i * 60000).toISOString() }; }); seen.revision = null; seen.data = null; await syncIpad(); for (const c of many) await tab('add', c.id, c.name, c.size);
const big = await tab('sync', '0'); assert.equal(Number(big.split('\t')[0]) >= 3000, true); ok(`3.000 HQs lidas: a lista inteira tem ${(JSON.stringify(shared()).length / 1048576).toFixed(2)} MB`);
child.stdin.write('quit\n'); server.close(); server.closeAllConnections?.(); console.log(`\n${n} verificações, todas certas`);
