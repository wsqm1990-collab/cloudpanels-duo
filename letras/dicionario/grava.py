"""The file that goes in the app: words in order, in packets that are opened one at a time."""
import sys, pickle, struct, zlib
from ler import DIC
def pack(book, out, size=32768):
    keys = sorted(book, key=lambda k: k.encode('utf-8'))
    blocks = []; cur = []; n = 0; first = None
    def close():
        nonlocal cur, n, first
        if not cur: return
        raw = '\n'.join(cur).encode('utf-8')
        c = zlib.compressobj(9, zlib.DEFLATED, -15, 9); z = c.compress(raw) + c.flush()
        blocks.append((first, z, len(raw))); cur = []; n = 0; first = None
    for k in keys:
        # The same word more than once: one after the other, and never in two packets.
        ls = []
        for head, senses, et in book[k]:
            ls.append(k + '\t' + '\x01'.join([head, et] + ['\x02'.join([g, u, '\x03'.join(ds)]) for g, u, ds in senses]))
        t = '\n'.join(ls)
        assert t.count('\n') == len(ls) - 1 and '\t' not in t.split('\t', 1)[1].replace('\n' + k + '\t', ''), k
        if n and n + len(t.encode()) > size: close()
        if first is None: first = k
        cur.append(t); n += len(t.encode()) + 1
    close()
    head = b''; at = 0
    for f, z, r in blocks:
        b = f.encode('utf-8'); head += struct.pack('>H', len(b)) + b + struct.pack('>III', at, len(z), r); at += len(z)
    data = b'DIC1' + struct.pack('>II', len(blocks), len(head)) + head + b''.join(z for _, z, _ in blocks)
    open(out, 'wb').write(data)
    return len(keys), len(blocks), len(data)
if __name__ == '__main__':
    b = pickle.load(open(DIC + '/livro.pickle', 'rb'))
    for s in ([int(sys.argv[2])] if len(sys.argv) > 2 else (16384, 32768, 65536)): print(s, pack(b, sys.argv[1], s))
