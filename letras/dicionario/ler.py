"""The entries of Dicionario Aberto, one by one."""
import re, glob, html, os

DIC = os.environ.get('DIC', '.')

def entries():
    for f in sorted(glob.glob(DIC + '/xml/xmls/*.xml')):
        t = open(f, encoding='utf-8', errors='replace').read()
        for e in re.findall(r'<entry\b.*?</entry>', t, re.S):
            o = re.search(r'<orth>(.*?)</orth>', e, re.S)
            if not o: continue
            yield html.unescape(re.sub(r'\s+', ' ', o.group(1)).strip()), e
