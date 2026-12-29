// Os servidores de mentira para o emulador, com uma porta de controle: POST /mesa {comando}.
import { servidor, Pasta, Conta, rar4, rar5, zip } from './servidor.mjs'; import fs from 'node:fs';
const port = Number(process.argv[2] || 8765), here = new URL('.', import.meta.url).pathname;
const pages = Array.from({ length: 60 }, (_, i) => ({ name: `pag ${i + 1}.jpg`, data: fs.readFileSync(`${here}paginas/${String(i + 1).padStart(3, '0')}.jpg`) }));
const series = {}; for (let v = 1; v <= 12; v++) series[`Série Longa ${v}.cbz`] = zip(pages.slice(0, 6));
const pasta = new Pasta('Quadrinhos', { 'Omnibus': { 'Saga Omnibus 1.cbr': rar4(pages, 6_500_000), 'Saga Omnibus 2.cbr': rar5(pages, 6_500_000, true) }, 'Séries': series, 'Avulsa pequena.cbr': rar5(pages.slice(0, 20)), 'Zine.cbz': zip(pages.slice(0, 12)), 'Balões.cbz': zip([{ name: '1.jpg', data: fs.readFileSync(`${here}paginas/baloes.jpg`) }, ...pages.slice(1, 5)]) });
// A conta em que essa pasta está, com outras coisas dentro. A senha e o código são de ensaio.
const nada = [{ n: 3000, get: (a, b) => Buffer.alloc(b - a) }], edicao = a => zip(pages.slice(a, a + 6));
const conta = new Conta({ email: 'leitor@example.com', senha: 'senha-do-mega', codigo: '123456', pasta, tree: { HQs: { Quadrinhos: 'pasta', 'Só na conta': { 'Especial 1.cbz': edicao(20), 'Especial 2.cbz': edicao(30), 'Lidas': { 'Especial 0.cbz': edicao(10) } } }, Fotos: { 'Viagem': { 'praia.jpg': nada } }, Trabalho: { 'contrato.docx': nada } }, lixo: { 'Jogada fora.cbz': edicao(0) } });
// Uma biblioteca do tamanho das de verdade: milhares de HQs, em muitas pastas, com nomes de todo jeito.
const SERIES = { Marvel: ['Amazing Spider-Man', 'Uncanny X-Men', 'Demolidor', 'Homem-Aranha Ultimate', 'Os Vingadores', 'Quarteto Fantástico', 'Thor', 'Hulk', 'Capitão América', 'Homem de Ferro', 'Justiceiro', 'Novos Mutantes', 'Excalibur', 'Wolverine', 'Doutor Estranho', 'Surfista Prateado'], DC: ['Batman', 'Detective Comics', 'Liga da Justiça', 'Lanterna Verde', 'Superman', 'Action Comics', 'Mulher-Maravilha', 'Flash', 'Aquaman', 'Novos Titãs', 'Crise nas Infinitas Terras', 'Monstro do Pântano'], Image: ['Spawn', 'Saga', 'Invencível', 'The Walking Dead', 'Radiant Black'], 'Outras editoras': ['Hellboy', 'Sandman', 'Turma da Mônica Jovem', 'Akira', 'Tex', 'Blade - A Lâmina do Imortal', 'Gen Pés Descalços'] };
function muitas(n) {
  const out = {}, folhas = zip(pages.slice(0, 2)), outras = zip(pages.slice(2, 4)), todas = Object.entries(SERIES).flatMap(([e, l]) => l.map(s => [e, s]));
  const poe = (onde, nome) => { let d = out; for (const p of onde) d = d[p] ||= {}; d[nome] = nome.endsWith('.cbr') ? outras : folhas; };
  const nome = (s, v, k, i) => { const ano = 1963 + (i * 7) % 60; return i % 3 === 0 ? `${s} v${v} #${String(k).padStart(3, '0')} (${ano}) (Digital) (Zone-Empire).cbz` : i % 3 === 1 ? `${s} ${String(k).padStart(3, '0')} (${ano}) [SQ].cbr` : `${s} - Volume ${v} - Edição ${k}.cbz`; };
  // Muitas soltas na mesma pasta, e muitas pastas no mesmo lugar.
  const soltas = Math.floor(n / 4), sos = Math.min(400, Math.floor(n / 10));
  for (let i = 0; i < soltas; i++) poe(['Tudo solto'], nome(`Herói Número ${1 + i % 260}`, 1, 1 + Math.floor(i / 260), i));
  for (let i = 0; i < sos; i++) poe(['Arquivo', `Edição Especial ${String(i + 1).padStart(3, '0')}`], nome('Especial', 1, i + 1, i));
  for (let i = 0; i < n - soltas - sos; i++) { const [e, s] = todas[i % todas.length], v = 1 + Math.floor(i / todas.length / 40), k = 1 + Math.floor(i / todas.length); poe([e, s, `Volume ${v}`], nome(s, v, k, i)); }
  return out;
}
const s = servidor({ pasta, conta, delay: 60 }), base = s.http.listeners('request')[0]; s.http.removeAllListeners('request');
// As capas dos jogos, das duas coleções, com as imagens que o ensaio deixou em /tmp/capas. A segunda diz só o nome quando uma é igual à outra.
function capa(req, res) {
  const [, , lugar, onde, nome] = req.url.split('/').map(decodeURIComponent), f = `/tmp/capas/${onde}/${nome}`;
  s.log.push(`capa ${lugar} ${onde}/${nome}`);
  if (s.semcapas === 2 || s.semcapas === 1 && lugar === '0') return req.socket.destroy();
  if (!fs.existsSync(f)) { res.writeHead(404); return res.end('nada'); }
  const b = fs.readFileSync(f); res.writeHead(200, { 'content-type': 'image/png', 'content-length': b.length }); res.end(b);
}
s.http.on('request', async (req, res) => { if (req.url === '/ia') return ia(req, res); if (req.url.startsWith('/capas/')) return capa(req, res); if (req.url !== '/mesa') return base(req, res); const chunks = []; for await (const c of req) chunks.push(c); const q = JSON.parse(Buffer.concat(chunks).toString() || '{}'); let r = {};
  if (q.set) Object.assign(s, q.set); if (q.clear) { s.log.length = 0; s.sent = 0; } if (q.remote) { const email = 'leitor@example.com', row = s.rows.get(email) || { data: { v: 1, progress: {} }, revision: 0 }; Object.assign(row.data.progress, q.remote); if (q.collections) row.data.collections = q.collections; row.revision++; s.rows.set(email, row); }
  // HQs com as páginas guardadas fora de ordem, como tantos CBR: a capa verdadeira não é a primeira do arquivo.
  if (q.conta?.embaralhadas) { const de = l => l.map(n => pages[n - 1]), ate = n => Array.from({ length: n }, (_, i) => i + 1), solta = n => ate(n).sort((a, b) => a * 37 % 101 - b * 37 % 101), meio = [...ate(20).slice(4), ...ate(4)];
    conta.walk({ 'Fora de ordem': { 'Embaralhada 1.cbr': rar4(de(solta(20))), 'Embaralhada 2.cbr': rar5(de(meio)), 'Direita 3.cbr': rar4(de(ate(20))), 'Trocada 4.cbz': rar4(de(solta(24))), 'Zipada 5.cbz': zip(de(solta(12))), 'Grande 6.cbr': rar4(de(solta(60)), 700_000) } }, conta.root, ''); r.ordem = solta(20); }
  // Jogos na conta: os livres que vêm com o app, com outros nomes; um dentro de um ZIP; e um texto que termina como os do Mega Drive.
  if (q.conta?.jogos) { const jogo = n => fs.readFileSync(new URL(`../../assets/jogos/${n}`, import.meta.url)), solto = b => [{ n: b.length, get: (x, y) => b.subarray(x, y) }];
    const disco = n => fs.existsSync('/tmp/ps1/ensaio.bin') ? n(fs.readFileSync('/tmp/ps1/ensaio.bin')) : {};
    // Um disco de PlayStation em duas partes, e um arquivo do mesmo jeito que não é jogo, numa pasta que nada diz.
    conta.walk({ Backup: disco(b => ({ 'Nave do MEGA (Brazil) (Track 1).bin': solto(b), 'Nave do MEGA (Brazil).cue': solto(Buffer.from('FILE "Nave do MEGA (Brazil) (Track 1).bin" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n')) })), Programas: disco(b => ({ 'instalador.iso': solto(Buffer.alloc(b.length)) })) }, conta.root, '');
    conta.walk({ Jogos: { 'Game Boy': { 'Corrida Renegada (World).gb': solto(jogo('renegade-rush.gb')) }, Mega: { 'Castelo, O (Europe) [!].md': solto(jogo('dragons-castle.md')) }, 'Nintendinho.zip': zip([{ name: 'Bro Voador (E).nes', data: jogo('super-tilt-bro.nes') }]) }, Textos: { 'leia-me.md': solto(Buffer.from('# Um texto\n'.repeat(900))) } }, conta.root, ''); }
  // Uma pasta deste computador, com tudo o que tem dentro, como se estivesse na conta: arquivos de verdade, também os que não cabem na memória.
  if (q.conta?.pasta) { const arvore = d => Object.fromEntries(fs.readdirSync(d, { withFileTypes: true }).map(e => { const f = `${d}/${e.name}`; if (e.isDirectory()) return [e.name, arvore(f)]; const fd = fs.openSync(f, 'r'); return [e.name, [{ n: fs.fstatSync(fd).size, get: (a, b) => { const o = Buffer.alloc(b - a); fs.readSync(fd, o, 0, b - a, a); return o; } }]]; })); conta.walk(arvore(q.conta.pasta), conta.root, ''); }
  if (q.conta?.peso) { conta.walk({ COMICS: muitas(q.conta.peso) }, conta.root, ''); r.quantas = conta.files.size; }
  if (q.conta) { const c = q.conta, h = n => [...conta.files].filter(([k, f]) => f.name === n && conta.get(k)).at(-1)?.[0]; if (c.encerrar) conta.sessions.clear(); if (c.nova) conta.put(c.nova, edicao(40), conta.at.get(c.em)); if (c.mover) conta.move(h(c.mover), conta.at.get(c.para)); if (c.renomear) conta.rename(h(c.renomear), c.como); if (c.apagar) conta.drop(h(c.apagar)); if ('codigo' in c) conta.codigo = c.codigo; if (c.v) conta.lock('senha-do-mega', c.v); }
  if (q.get) r = { sessoes: conta.sessions.size, link: pasta.link, log: s.log, sent: s.sent, solved: s.solved, shared: s.rows.get('leitor@example.com') || null, files: Object.fromEntries([...pasta.files].map(([h, f]) => [f.name, { h, size: f.parts.reduce((a, p) => a + p.n, 0) }])) };
  res.writeHead(200, { 'content-type': 'application/json' }); res.end(JSON.stringify(r)); });
s.http.listen(port, '0.0.0.0', () => console.log('mesa pronta', pasta.link));

// ---- Uma IA de mentira: usa as ferramentas do app e responde sempre do mesmo jeito ----
const falas = { language: 'en-US', mood: 'mystery', intensity: 2, ambience: 'rain', lines: [
  { x: .3, y: .16, kind: 'caption', speaker: 'narrador', voice: 'narrator', tone: 'normal', text: 'The signal came back at midnight.', translation: 'O sinal voltou à meia-noite.' },
  { x: .7, y: .36, kind: 'speech', speaker: 'Lia', voice: 'woman', tone: 'normal', text: 'Did you hear that?', translation: 'Você ouviu isso?' },
  { x: .32, y: .62, kind: 'speech', speaker: 'Téo', voice: 'man', tone: 'whisper', text: 'Someone is still out there.', translation: 'Ainda tem alguém lá fora.' },
  { x: .5, y: .84, kind: 'sfx', sound: 'explosion', speaker: '', voice: 'man', tone: 'normal', text: 'Kaboom', translation: 'Cabum' }] };
async function ia(req, res) {
  if (s.down) return req.socket.destroy();
  const chunks = []; for await (const c of req) chunks.push(c); const q = JSON.parse(Buffer.concat(chunks).toString());
  s.log.push('ia ' + (req.headers['x-api-key'] ? 'com chave' : 'sem chave') + ' ' + q.model);
  const reply = (stop_reason, ...content) => { res.writeHead(200, { 'content-type': 'application/json' }); res.end(JSON.stringify({ type: 'message', role: 'assistant', stop_reason, content })); };
  if (req.headers['x-api-key'] !== 'sk-ant-ensaio-0000000000000000000000') { res.writeHead(401, { 'content-type': 'application/json' }); return res.end('{"type":"error","error":{"type":"authentication_error"}}'); }
  await new Promise(r => setTimeout(r, 700));
  const last = q.messages.at(-1).content, first = q.messages.filter(m => typeof m.content === 'string').at(-1)?.content || '';
  const pedido = Array.isArray(last) ? last.filter(b => b.type === 'text').map(b => b.text).join('\n') : '';
  if (/\[vazio\]|"itens"/.test(pedido)) { // A caneta que vira texto: a imagem fica guardada, para conferir o que sairia do tablet.
    const im = last.find(b => b.type === 'image').source; s.folhas = (s.folhas || 0) + 1; fs.writeFileSync(`test-out/ia-folha-${s.folhas}.${im.media_type.split('/')[1]}`, Buffer.from(im.data, 'base64')); fs.writeFileSync(`test-out/ia-pedido-${s.folhas}.txt`, pedido);
    if (!/"itens"/.test(pedido)) return reply('end_turn', { type: 'text', text: s.escrita || 'Levar os exames\nRua das Flores, 120' });
    const datas = [...pedido.matchAll(/\((\d{4}-\d\d-\d\d)\)/g)].map(m => m[1]), hoje = Date.parse(datas[0]), aberto = datas[1], em = n => new Date(hoje + n * 864e5).toISOString().slice(0, 10), quinta = (11 - new Date(hoje).getUTCDay()) % 7 || 7;
    const itens = s.agenda === 'varios' ? [{ titulo: 'Feira', dia: em(2), hora: '09:00', ate: '', repete: 'semana', nota: '', tarefa: false }, { titulo: 'Aniversário da mãe', dia: em(12), hora: '', ate: '', repete: 'ano', nota: '', tarefa: false }, { titulo: 'Pagar a luz', dia: '', hora: '', ate: '', repete: '', nota: '', tarefa: true }] : s.agenda === 'nenhum' ? [] : [{ titulo: 'Dentista', dia: em(quinta), hora: '15:00', ate: '', repete: '', nota: 'Levar os exames', tarefa: false }];
    return reply('end_turn', { type: 'text', text: '```json\n' + JSON.stringify({ texto: s.agenda === 'varios' ? 'feira sexta 9h\naniversário da mãe dia 12\npagar a luz' : s.agenda === 'nenhum' ? 'hoje foi um dia bom\nli três HQs' : 'Dentista quinta 15h', aberto, itens }) + '\n```' });
  }
  if (/You design the touch controls/.test(pedido)) return controle(q, last, pedido, reply, res);
  if (Array.isArray(last) && last.some(b => b.type === 'image')) return reply('end_turn', { type: 'text', text: JSON.stringify(falas) });
  const results = Array.isArray(last) ? last.filter(b => b.type === 'tool_result').map(b => b.content).join('\n') : '';
  const refs = [...new Set([...results.matchAll(/\[\[(c\d+)\]\]/g)].map(m => m[1]))];
  if (!results) return reply('tool_use', { type: 'text', text: 'Vou olhar.' }, { type: 'tool_use', id: 't1', name: 'search_library', input: { query: 'Série Longa' } });
  if (/ordem|order|orden|ordre|ordine|reihenfolge/i.test(first) && !/Cartão mostrado|Card shown|Tarjeta mostrada|Carte affichée|Scheda mostrata|Karte angezeigt/.test(results)) return reply('tool_use', { type: 'tool_use', id: 't2', name: 'propose_collection', input: { name: 'Série Longa em ordem', order: [...refs.slice(0, 4).map(ref => ({ ref })), { missing: 'Série Longa #13' }] } });
  if (/Cartão mostrado|Card shown|Tarjeta mostrada|Carte affichée|Scheda mostrata|Karte angezeigt/.test(results)) return reply('end_turn', { type: 'text', text: 'Montei a ordem da **Série Longa** com o que você tem. Falta só a edição 13. É só conferir e confirmar no cartão.' });
  return reply('end_turn', { type: 'text', text: `Para agora, eu iria de [[${refs[0]}]]: começa leve e pega ritmo rápido.\n\nDepois:\n- [[${refs[1]}]]\n- [[${refs[2]}]]\n\nVocê tem as **doze edições**, então dá para ler de uma vez.` });
}

// ---- O controle de um jogo, como ela o faria: o pedido e a foto ficam guardados, para conferir o que sairia do tablet ----
const b = (label, sign, press, does, mais = {}) => ({ label, sign, press, does, reach: 'near', mode: 'hold', hand: 'right', ...mais });
const castelo = { game: "Dragon's Castle", known: 'yes', color: '#ff9f5a', stick: '8', analog: false, six_buttons: false, full_push: '', full_push_label: '', tip: 'Segure a magia longe dos inimigos: ela demora mais que a vassoura.',
  buttons: [b('Mágica', 'magic', 'A', 'Outro ataque, que vale mais pontos'), b('Bater', 'sword', 'B', 'Bate com a vassoura', { reach: 'main' }), b('Pular', 'jump', 'C', 'Pula'), b('Voar', 'fly', 'Z', 'Este botão não existe'), b('Pausar', 'pause', 'START', 'Para o jogo')] };
const disco = { game: 'Quadrado', known: 'partly', color: '#7fd0ff', stick: '8', analog: true, full_push: '', full_push_label: '', tip: 'Empurre pouco para andar devagar.',
  buttons: [b('Forte', 'bomb', 'CROSS', 'Treme com força', { reach: 'main' }), b('Leve', 'bolt', 'CIRCLE', 'Treme de leve'), b('Médio', 'star', 'TRIANGLE', 'Treme mais ou menos'), b('Pouco', 'drop', 'SQUARE', 'Treme pouco'), b('Olhar', 'eye', 'L1', 'Olha em volta', { hand: 'left' }), b('Mapa', 'map', 'SELECT', 'Mostra o mapa'), b('Pausar', 'pause', 'START', 'Para o jogo')] };
const forca = n => ({ strength: n });
const luta = { game: 'Rua de Briga', known: 'yes', color: '#e8533a', arrangement: 'rows', stick: '8', analog: false, full_push: '', full_push_label: '', tip: '',
  buttons: [b('Soco leve', 'punch', 'Y', 'Um soco rápido', forca(1)), b('Soco médio', 'punch', 'X', 'Um soco', forca(2)), b('Soco forte', 'punch', 'L', 'Um soco que derruba', forca(3)), b('Chute leve', 'kick', 'B', 'Um chute rápido', forca(1)), b('Chute médio', 'kick', 'A', 'Um chute', forca(2)), b('Chute forte', 'kick', 'R', 'Um chute que derruba', forca(3)), b('Agarrar', 'grab', 'X+A', 'Agarra e joga longe', { reach: 'far' }), b('Pausar', 'pause', 'START', 'Para o jogo')] };
async function controle(q, last, pedido, reply, res) {
  s.controles = (s.controles || 0) + 1;
  const im = last.find(x => x.type === 'image')?.source, n = s.controles, modo = s.controle || '';
  if (im) fs.writeFileSync(`test-out/ia-controle-${n}.jpg`, Buffer.from(im.data, 'base64'));
  fs.writeFileSync(`test-out/ia-controle-${n}.txt`, pedido + '\n\n' + JSON.stringify(q.output_config || 'sem forma'));
  const recusa = (codigo, tipo) => { res.writeHead(codigo, { 'content-type': 'application/json' }); res.end(JSON.stringify({ type: 'error', error: { type: tipo, message: tipo } })); };
  if (modo === 'sem-forma' && q.output_config) return recusa(400, 'invalid_request_error');
  if (modo === 'sem-credito') { res.writeHead(400, { 'content-type': 'application/json' }); return res.end('{"type":"error","error":{"type":"invalid_request_error","message":"Your credit balance is too low"}}'); }
  if (modo === 'calma') await new Promise(r => setTimeout(r, 5000));
  if (modo === 'demora') await new Promise(r => setTimeout(r, 32000));
  if (modo === 'nada') return reply('end_turn', { type: 'text', text: 'Não conheço esse jogo.' });
  // O que ele pediu volta como mais um botão.
  const quer = pedido.match(/The player asks for this, about the controller: "([^"]*)"/)?.[1], o = JSON.parse(JSON.stringify(/Console: Sony PlayStation/.test(pedido) ? disco : /Console: Super Nintendo/.test(pedido) ? luta : castelo));
  if (quer) o.buttons.splice(4, 0, b('Fugir', 'run', 'DOWN+C', 'Pula para baixo e sai de perto'), b('Girar', 'special', 'DOWN, DOWN+FORWARD, FORWARD+B', 'Um golpe em sequência', { mode: 'sequence' }), b('Guardar', 'block', 'A+B', 'Fica apertado até tocar de novo', { mode: 'toggle', reach: 'far' }));
  if (modo === 'palpite') { o.known = 'no'; o.game = ''; }
  return reply('end_turn', { type: 'text', text: modo === 'sem-forma' ? 'Aqui está:\n```json\n' + JSON.stringify(o) + '\n```' : JSON.stringify(o) });
}
