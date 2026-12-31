// Os servidores de mentira para o emulador, com uma porta de controle: POST /mesa {comando}.
import { servidor, Pasta, Conta, rar4, rar5, zip } from './servidor.mjs'; import fs from 'node:fs';
const port = Number(process.argv[2] || 8765), here = new URL('.', import.meta.url).pathname;
const pages = Array.from({ length: 60 }, (_, i) => ({ name: `pag ${i + 1}.jpg`, data: fs.readFileSync(`${here}paginas/${String(i + 1).padStart(3, '0')}.jpg`) }));
const series = {}; for (let v = 1; v <= 12; v++) series[`Série Longa ${v}.cbz`] = zip(pages.slice(0, 6));
// Só no ensaio do leitor: uma pasta deste computador, com HQs de outros tipos.
const extra = process.env.EXTRA && fs.existsSync(process.env.EXTRA) ? { Fechadas: Object.fromEntries(fs.readdirSync(process.env.EXTRA).map(n => { const b = fs.readFileSync(`${process.env.EXTRA}/${n}`); return [n, [{ n: b.length, get: (x, y) => b.subarray(x, y) }]]; })) } : {};
const pasta = new Pasta('Quadrinhos', { ...extra, 'Omnibus': { 'Saga Omnibus 1.cbr': rar4(pages, 6_500_000), 'Saga Omnibus 2.cbr': rar5(pages, 6_500_000, true) }, 'Séries': series, 'Avulsa pequena.cbr': rar5(pages.slice(0, 20)), 'Zine.cbz': zip(pages.slice(0, 12)), 'Balões.cbz': zip([{ name: '1.jpg', data: fs.readFileSync(`${here}paginas/baloes.jpg`) }, ...pages.slice(1, 5)]) });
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
s.http.on('request', async (req, res) => { if (req.url === '/ia') return ia(req, res); if (req.url.startsWith('/wiki?')) return wiki(req, res); if (req.url.startsWith('/capas/')) return capa(req, res); if (req.url !== '/mesa') return base(req, res); const chunks = []; for await (const c of req) chunks.push(c); const q = JSON.parse(Buffer.concat(chunks).toString() || '{}'); let r = {};
  if (q.set) Object.assign(s, q.set); if (q.clear) { s.log.length = 0; s.sent = 0; } if (q.remote) { const email = 'leitor@example.com', row = s.rows.get(email) || { data: { v: 1, progress: {} }, revision: 0 }; Object.assign(row.data.progress, q.remote); if (q.collections) row.data.collections = q.collections; row.revision++; s.rows.set(email, row); }
  // HQs com as páginas guardadas fora de ordem, como tantos CBR: a capa verdadeira não é a primeira do arquivo.
  if (q.conta?.embaralhadas) { const de = l => l.map(n => pages[n - 1]), ate = n => Array.from({ length: n }, (_, i) => i + 1), solta = n => ate(n).sort((a, b) => a * 37 % 101 - b * 37 % 101), meio = [...ate(20).slice(4), ...ate(4)];
    conta.walk({ 'Fora de ordem': { 'Embaralhada 1.cbr': rar4(de(solta(20))), 'Embaralhada 2.cbr': rar5(de(meio)), 'Direita 3.cbr': rar4(de(ate(20))), 'Trocada 4.cbz': rar4(de(solta(24))), 'Zipada 5.cbz': zip(de(solta(12))), 'Grande 6.cbr': rar4(de(solta(60)), 700_000) } }, conta.root, ''); r.ordem = solta(20); }
  // Jogos na conta: os livres que vêm com o app, com outros nomes; um dentro de um ZIP; e um texto que termina como os do Mega Drive.
  if (q.conta?.jogos) { const jogo = n => fs.readFileSync(new URL(`../../assets/jogos/${n}`, import.meta.url)), solto = b => [{ n: b.length, get: (x, y) => b.subarray(x, y) }];
    conta.walk({ Jogos: { Avanco: { 'Corrida Renegada (World).gba': solto(jogo('the-hat-chooses-the-wizard.gba')) }, Mega: { 'Castelo, O (Europe) [!].md': solto(jogo('dragons-castle.md')) }, 'Super.zip': zip([{ name: 'Bruxo Voador (E).sfc', data: jogo('horizontal-shooter.sfc') }]) }, Textos: { 'leia-me.md': solto(Buffer.from('# Um texto\n'.repeat(900))) } }, conta.root, ''); }
  // Uma pasta deste computador, com tudo o que tem dentro, como se estivesse na conta: arquivos de verdade, também os que não cabem na memória.
  if (q.conta?.pasta) { const arvore = d => Object.fromEntries(fs.readdirSync(d, { withFileTypes: true }).map(e => { const f = `${d}/${e.name}`; if (e.isDirectory()) return [e.name, arvore(f)]; return [e.name, [{ n: fs.statSync(f).size, get: (a, b) => { const fd = fs.openSync(f, 'r'), o = Buffer.alloc(b - a); fs.readSync(fd, o, 0, b - a, a); fs.closeSync(fd); return o; } }]]; })); conta.walk(arvore(q.conta.pasta), conta.root, ''); }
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
  const sis = typeof q.system === 'string' ? q.system : '';
  if (/names in the balloons|collected comics volume/.test(sis) || q.tools?.some(t => /^show_|^set_tip$/.test(t.name))) return leitor(q, sis, reply);
  if (q.tools?.some(t => /^(meaning|translation|who)$/.test(t.name))) return livro(q, sis, reply);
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
  if (Array.isArray(last) && last.some(b => b.type === 'image')) {
    const o = JSON.parse(JSON.stringify(s.falas === 'farol' ? farol : falas)); s.paginas = (s.paginas || 0) + 1; s.log.push(`ia pagina ${s.paginas}${/"kind":"scene"/.test(sis) ? ' com cenas' : ''}`);
    if (/"kind":"scene"/.test(sis)) { const e = /Write it in natural English/.test(sis); o.lines.splice(3, 0, { x: .7, y: .5, kind: 'scene', text: e ? 'Lia looks out of the window.' : 'Lia olha pela janela.' }); o.lines.unshift({ x: .5, y: .17, kind: 'scene', text: e ? 'Lia runs along the harbour wall.' : 'Lia corre pelo muro do porto, à noite.' }); }
    return reply('end_turn', { type: 'text', text: JSON.stringify(o) });
  }
  const results = Array.isArray(last) ? last.filter(b => b.type === 'tool_result').map(b => b.content).join('\n') : '';
  const refs = [...new Set([...results.matchAll(/\[\[(c\d+)\]\]/g)].map(m => m[1]))];
  if (!results) return reply('tool_use', { type: 'text', text: 'Vou olhar.' }, { type: 'tool_use', id: 't1', name: 'search_library', input: { query: 'Série Longa' } });
  if (/ordem|order|orden|ordre|ordine|reihenfolge/i.test(first) && !/Cartão mostrado|Card shown|Tarjeta mostrada|Carte affichée|Scheda mostrata|Karte angezeigt/.test(results)) return reply('tool_use', { type: 'tool_use', id: 't2', name: 'propose_collection', input: { name: 'Série Longa em ordem', order: [...refs.slice(0, 4).map(ref => ({ ref })), { missing: 'Série Longa #13' }] } });
  if (/Cartão mostrado|Card shown|Tarjeta mostrada|Carte affichée|Scheda mostrata|Karte angezeigt/.test(results)) return reply('end_turn', { type: 'text', text: 'Montei a ordem da **Série Longa** com o que você tem. Falta só a edição 13. É só conferir e confirmar no cartão.' });
  return reply('end_turn', { type: 'text', text: `Para agora, eu iria de [[${refs[0]}]]: começa leve e pega ritmo rápido.\n\nDepois:\n- [[${refs[1]}]]\n- [[${refs[2]}]]\n\nVocê tem as **doze edições**, então dá para ler de uma vez.` });
}

// ---- O controle de um jogo, como ela o faria: o pedido e a foto ficam guardados, para conferir o que sairia do tablet ----
const b = (label, sign, press, does, mais = {}) => ({ label, sign, press, does, reach: 'near', mode: 'hold', hand: 'right', ...mais });
const castelo = { game: "Dragon's Castle", known: 'yes', color: '#ff9f5a', stick: '8', six_buttons: false, full_push: '', full_push_label: '', tip: 'Segure a magia longe dos inimigos: ela demora mais que a vassoura.',
  buttons: [b('Mágica', 'magic', 'A', 'Outro ataque, que vale mais pontos'), b('Bater', 'sword', 'B', 'Bate com a vassoura', { reach: 'main' }), b('Pular', 'jump', 'C', 'Pula'), b('Voar', 'fly', 'Z', 'Este botão não existe'), b('Pausar', 'pause', 'START', 'Para o jogo')] };
const forca = n => ({ strength: n });
const luta = { game: 'Rua de Briga', known: 'yes', color: '#e8533a', arrangement: 'rows', stick: '8', full_push: '', full_push_label: '', tip: '',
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
  const quer = pedido.match(/The player asks for this, about the controller: "([^"]*)"/)?.[1], o = JSON.parse(JSON.stringify(/Console: Super Nintendo/.test(pedido) ? luta : castelo));
  if (quer) o.buttons.splice(4, 0, b('Fugir', 'run', 'DOWN+C', 'Pula para baixo e sai de perto'), b('Girar', 'special', 'DOWN, DOWN+FORWARD, FORWARD+B', 'Um golpe em sequência', { mode: 'sequence' }), b('Guardar', 'block', 'A+B', 'Fica apertado até tocar de novo', { mode: 'toggle', reach: 'far' }));
  if (modo === 'palpite') { o.known = 'no'; o.game = ''; }
  return reply('end_turn', { type: 'text', text: modo === 'sem-forma' ? 'Aqui está:\n```json\n' + JSON.stringify(o) + '\n```' : JSON.stringify(o) });
}

// ---- O leitor: os nomes de um balão, o cartão de cada um, e um volume grande lido inteiro. Gente e lugares inventados. ----
const fala = (x, y, speaker, voice, text, translation, kind = 'speech') => ({ x, y, kind, speaker, voice, tone: 'normal', text, translation });
const farol = { language: 'en-US', mood: 'mystery', intensity: 2, ambience: 'wind', lines: [
  fala(.26, .07, 'narrador', 'narrator', 'Three nights after the fire.', 'Três noites depois do incêndio.', 'caption'),
  fala(.66, .14, 'Lia', 'woman', 'Ondina Vale is back in Port Cinnabar!', 'A Ondina Vale voltou a Port Cinnabar!'),
  fala(.26, .41, 'Tomas', 'man', 'Then the Tin Choir already knows.', 'Então o Coro de Lata já sabe.'),
  fala(.74, .41, 'Lia', 'woman', 'She will need us, Tomas.', 'Ela vai precisar de nós, Tomas.'),
  fala(.33, .73, 'Tomas', 'man', 'Nobody says that name in this house.', 'Ninguém diz esse nome nesta casa.'),
  fala(.72, .81, 'Lia', 'woman', 'This time I will.', 'Desta vez eu digo.')] };
const nome = (line, name, who, kind, wiki) => ({ line, name, who, kind, wiki });
const NOMES = { names: [nome(2, 'Ondina Vale', 'Ondina Vale', 'character', 'Ondina Vale'), nome(2, 'Port Cinnabar', 'Port Cinnabar', 'place', ''), nome(3, 'Tin Choir', 'The Tin Choir', 'team', 'Tin Choir'), nome(4, 'Tomas', 'Tomas Reed', 'character', '')], speakers: [{ name: 'Lia', who: 'Lia Marsh', kind: 'character', wiki: '' }, { name: 'Tomas', who: 'Tomas Reed', kind: 'character', wiki: '' }] };
const ONDE = { show_who: { name: 'Ondina Vale', role: 'Faroleira de Port Cinnabar', who: 'Guarda o farol da baía e enxerga no escuro como se fosse dia. Fala pouco e fica sempre do lado de quem está no mar.', origin: 'Cresceu no farol com o avô, e herdou dele a lente que mostra o que a neblina esconde.' },
  show_past: { before: true, sofar: 'Em O Primeiro Naufrágio (1997), ela apagou o farol de propósito para salvar um barco, e o Coro de Lata a expulsou da cidade. Desde então ninguém fala dela em voz alta.', relations: [{ with: 'Tomas', text: 'Ele a levou embora no barco dele, na noite em que ela foi expulsa.' }, { with: 'Lia Marsh', text: 'Foi ela quem ensinou a Lia a ler os sinais da luz.' }] },
  show_card: { name: 'Port Cinnabar', role: 'Cidade à beira-mar', who: 'Um porto pequeno, de casas vermelhas, onde o farol manda mais do que o prefeito.', origin: '', before: true, sofar: 'Metade dela queimou poucas noites atrás.', relations: [] },
  show_more: { before: { title: 'Farol #1: O Primeiro Naufrágio', series: 'Farol', number: '1', year: '1997', note: 'Ela apaga o farol e é expulsa da cidade.' }, stories: [{ title: 'Farol #0', series: 'Farol', number: '0', year: '1996', when: 'before', note: 'A infância dela com o avô.' }, { title: 'Farol #9: A Volta', series: 'Farol', number: '9', year: '1999', when: 'after' }], first: { title: 'Contos do Porto #4', series: 'Contos do Porto', number: '4', year: '1995', date: 'março de 1995' }, sources: [{ title: 'x', url: 'https://en.wikipedia.org/wiki/Ondina_Vale' }] } };
const COMECOS = [{ page: 1, kind: 'front', label: null }, { page: 5, kind: 'issue', label: 'Farol #1' }, { page: 25, kind: 'issue', label: 'Farol #?' }, { page: 33, kind: 'issue', label: null }, { page: 45, kind: 'issue', label: 'Farol #3' }, { page: 57, kind: 'extra', label: 'Esboços' }], PERTO = [{ page: 5, kind: 'issue', label: 'Farol #1' }, { page: 25, kind: 'issue', label: 'Farol #2' }, { page: 33, kind: 'none', label: null }, { page: 45, kind: 'issue', label: 'Farol #3' }];
function leitor(q, sis, reply) {
  const c = q.messages[0].content, texto = typeof c === 'string' ? c : c.filter(b => b.type === 'text').map(b => b.text).join('\n'), n = s.leitor = (s.leitor || 0) + 1, diz = o => reply('end_turn', { type: 'text', text: typeof o === 'string' ? o : JSON.stringify(o) });
  const forma = q.tools?.find(t => /^show_|^set_tip$/.test(t.name))?.name, que = forma || (/names in the balloons/.test(sis) ? 'nomes' : /pointed out as beginnings/.test(texto) ? 'perto' : 'folhas'); s.log.push('ia leitor ' + que);
  fs.writeFileSync(`test-out/ia-leitor-${String(n).padStart(2, '0')}-${que}.txt`, `${sis}\n\n----\n${texto}\n\n----\n${JSON.stringify({ tool_choice: q.tool_choice, output_config: q.output_config, tools: q.tools?.map(t => t.name) })}`);
  if (Array.isArray(c)) c.filter(b => b.type === 'image').forEach((b, i) => fs.writeFileSync(`test-out/ia-leitor-${String(n).padStart(2, '0')}-${que}-${i + 1}.jpg`, Buffer.from(b.source.data, 'base64')));
  if (que === 'nomes') return diz(NOMES);
  if (que === 'folhas') { if (s.volume === 'cai') { s.volume = ''; return diz('Não consegui ver.'); } return diz({ starts: COMECOS }); }
  if (que === 'perto') return diz('Aqui está:\n```json\n' + JSON.stringify({ pages: PERTO }) + '\n```');
  if (que === 'set_tip') return reply('tool_use', { type: 'tool_use', id: 'd1', name: que, input: /12 pages in|- pages 1–4: Cap/.test(texto) ? { note: 'Leia as páginas 5 a 8.', chapter: 'Capítulo 2', page: 5, endPage: 8 } : { note: 'Leia as páginas 5 a 24 e 45 a 56: Farol #1 e #3.', chapter: 'Farol #1', page: 5, endPage: 24, parts: [{ page: 5, endPage: 24, chapter: 'Farol #1' }, { page: 45, endPage: 56, chapter: 'Farol #3' }] } });
  return reply('tool_use', { type: 'tool_use', id: 'c1', name: que, input: ONDE[que] });
}
// O que se pergunta de um livro: o que uma palavra quer dizer, a tradução, e quem é alguém. O pedido fica guardado, para conferir o que sairia do tablet.
function livro(q, sis, reply) {
  const texto = q.messages[0].content, que = q.tools[0].name, n = s.livro = (s.livro || 0) + 1, mais = JSON.stringify({ tool_choice: q.tool_choice, output_config: q.output_config }); s.log.push('ia livro ' + que);
  fs.writeFileSync(`test-out/ia-livro-${String(n).padStart(2, '0')}-${que}.txt`, `${sis}\n\n----\n${texto}\n\n----\n${mais}`);
  const palavra = /(?:Words|Name): "([^"]*)"/.exec(texto)?.[1] || '';
  const input = que === 'meaning' ? { base: palavra.toLowerCase(), kind: 'substantivo', here: `Aqui, ${palavra} é o que faz a frase andar.`, also: ['outra coisa', 'mais uma'], same: ['parecida', 'vizinha'], translation: /written in: en/.test(texto) ? 'lâmpada' : '' }
    : que === 'translation' ? { text: 'Uma tradução de ensaio, para ver onde ela aparece.' } : { who: `${palavra} é a menina da casa ao lado, amiga dele desde pequena.`, ties: ['filha de Pádua', 'vizinha de Bentinho'] };
  return reply('tool_use', { type: 'tool_use', id: 'l1', name: que, input });
}
// A enciclopédia: um artigo que existe, um que não, e a busca.
const ARTIGO = 'Ondina Vale is a fictional lighthouse keeper in the Farol comics.\n\n== Fictional character biography ==\nRaised by her grandfather in the lighthouse of Port Cinnabar, she inherited the lens. In Farol #1 (1997) she put out the light to save a boat, and the Tin Choir drove her out of town. Tomas Reed took her away in his boat. She had taught Lia Marsh to read the signals.\n\n== Later years ==\nIn Farol #9 (1999) she comes back for good.\n';
function wiki(req, res) {
  const p = new URL(req.url, 'http://x').searchParams, t = p.get('titles'); s.log.push('wiki ' + (t ?? 'busca ' + p.get('srsearch')));
  const r = t == null ? { query: { search: [{ title: 'Ondina Vale' }] } } : t === 'Ondina Vale' ? { query: { pages: [{ title: t, extract: ARTIGO }] } } : { query: { pages: [{ title: t, missing: true }] } };
  res.writeHead(200, { 'content-type': 'application/json' }); res.end(JSON.stringify(r));
}
