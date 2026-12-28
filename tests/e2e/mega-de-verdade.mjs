// O que o MEGA de verdade responde a uma entrada com uma conta que não existe. Só serve para conferir se a conta de
// mentira dos ensaios (servidor.mjs) o imita bem. São poucos pedidos, e nenhuma conta de ninguém.
import crypto from 'node:crypto';
const un = s => Buffer.from(s, 'base64url'), user = 'ensaio-cloudeos@example.com', uh = b => Buffer.alloc(16, b).toString('base64url');
let id = 1000 + Math.floor(Math.random() * 1e8);
const pede = async (n, body, sum) => { const r = await fetch(`https://g.api.mega.co.nz/cs?id=${n}`, { method: 'POST', headers: { 'Content-Type': 'application/json', ...(sum ? { 'X-Hashcash': sum } : {}) }, body: JSON.stringify([body]) }), t = await r.text(); return { status: r.status, desafio: r.headers.get('x-hashcash'), t: t.slice(0, 160) }; };
const resolve = c => { const [, ease, , token] = c.split(':'), e = Number(ease), limit = ((e & 63) << 1) + 1 << (e >> 6) * 7 + 3, big = Buffer.concat(Array(262144).fill(un(token))), p = Buffer.alloc(4), t = Date.now(); for (let i = 0; ; i++) { p.writeUInt32LE(i); if (crypto.createHash('sha256').update(p).update(big).digest().readUInt32BE(0) <= limit) { console.log(`   desafio ${ease}: ${i + 1} tentativas, ${Date.now() - t} ms`); return `1:${token}:${p.toString('base64url')}`; } } };
const diz = (o, r) => console.log(`${o}: ${r.status} ${r.t || '(vazio)'}${r.desafio ? ' com desafio ' + r.desafio.slice(0, 22) + '…' : ''}`);
diz('us0', await pede(++id, { a: 'us0', user }));
let a = ++id, r = await pede(a, { a: 'us', user, uh: uh(1) }); diz('us', r); let sum = r.desafio && resolve(r.desafio);
if (sum) { diz('us, o mesmo pedido com a resposta', await pede(a, { a: 'us', user, uh: uh(1) }, sum)); diz('us, a mesma resposta outra vez, com outro número', await pede(++id, { a: 'us', user, uh: uh(1) }, sum)); }
a = ++id; r = await pede(a, { a: 'us', user, uh: uh(2) }); diz('us de novo', r); sum = r.desafio && resolve(r.desafio);
if (sum) { diz('us, o mesmo número com outro conteúdo e a resposta', await pede(a, { a: 'us', user, uh: uh(3), mfa: '123456' }, sum)); }
a = ++id; r = await pede(a, { a: 'us', user, uh: uh(2) }); diz('us pela terceira vez', r); sum = r.desafio && resolve(r.desafio);
if (sum) { await new Promise(x => setTimeout(x, 100000)); diz('us, com a resposta 100 s depois', await pede(a, { a: 'us', user, uh: uh(2) }, sum)); }
