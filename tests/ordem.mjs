// A ordem dos nomes tem de ser a mesma do iPad (Intl.Collator en, números por valor).
import { execFileSync } from 'node:child_process';
const c = new Intl.Collator('en', { numeric: true, sensitivity: 'base' }); let seed = 7; const rnd = n => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) % n;
const pieces = ['Saga', 'saga', 'Página', 'pagina', 'p', 'P', 'cover', 'zz', 'Édition', 'ação', 'œuvre', 'Straße', 'ŁÓDŹ', '(2019)', '[grupo]', '#', '-', '_', ' ', '.', ',', '&', '+', "'", '’', '–', '—', '…', '!', '¡', '~', '$', '€', '@', '=', '%', '/', '™', '°', '日本', 'Ж', 'é', 'ñ', 'Ç', 'ü', 'º', '·', '•', ';', '{', '}', '^', '`', '1', '01', '001', '10', '100', '2', '02', '9', '099', '20', '1000'];
const name = () => Array.from({ length: 1 + rnd(6) }, () => pieces[rnd(pieces.length)]).join('') + ['.jpg', '.JPG', '.png'][rnd(3)];
const pairs = Array.from({ length: 60000 }, () => { const a = name(); let b = name(); if (rnd(3) === 0) b = a.slice(0, rnd(a.length)) + name(); return [a, b]; });
const java = execFileSync('java', ['-cp', process.argv[2], 'os.cloudpanels.reader.Ordem'], { input: pairs.map(p => p.join('\t')).join('\n') + '\n', maxBuffer: 1e8, stdio: ['pipe', 'pipe', 'ignore'] }).toString().trim().split('\n').map(Number);
let bad = 0; pairs.forEach(([a, b], i) => { const js = Math.sign(c.compare(a, b)); if (js !== java[i] && bad++ < 12) console.log('difere', JSON.stringify([a, b]), 'iPad', js, 'Duo', java[i]); }); console.log(`${pairs.length} pares de nomes, ${bad} diferenças`);
if (bad) process.exit(1);
