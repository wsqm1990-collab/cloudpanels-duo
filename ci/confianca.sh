#!/usr/bin/env bash
# As conexões de verdade, do jeito que o tablet as faz: só com as raízes que vêm no app, e a enciclopédia respondendo a quem ele diz ser.
# Nada é enviado a ninguém. Uso: confianca.sh
set -uo pipefail
cd "$(dirname "$0")/.."
R=0
for h in g.api.mega.co.nz api.anthropic.com en.wikipedia.org api.github.com objects.githubusercontent.com release-assets.githubusercontent.com raw.githubusercontent.com thumbnails.libretro.com $(grep -o 'SYNC = "[^"]*"' src/os/cloudpanels/reader/Net.java | cut -d'"' -f2); do
  s=$(timeout 20 openssl s_client -connect "$h:443" -servername "$h" -CAfile assets/public-roots.pem -no-CApath -verify_return_error < /dev/null 2>&1)
  if grep -q "Verify return code: 0" <<< "$s"; then echo "ok    $h · $(grep -m1 'issuer=' <<< "$s" | cut -c1-110)"; else echo "FALHA $h · $(grep -m2 -i 'verify error\|unable\|errno' <<< "$s" | tr '\n' ' ')"; R=1; fi
done
QUEM="$(grep -o '"CLOUDE-OS[^"]*"' src/os/cloudpanels/reader/Net.java | head -1 | tr -d '"')"
for q in 'redirects=1&prop=extracts%7Cpageprops&ppprop=disambiguation&explaintext=1&exsectionformat=wiki&titles=Lighthouse+keeper' 'list=search&srlimit=6&srnamespace=0&srprop=&srsearch=lighthouse+keeper+comics'; do
  curl -sS -A "$QUEM" -o /tmp/w.json -w "enciclopédia: %{http_code}, %{size_download} bytes, em %{time_total} s\n" "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&$q"
  python3 -I - <<'PY'
import json
try:
    q = json.load(open('/tmp/w.json'))['query']
    p = q.get('pages')
    print('     ', (p[0]['title'], len(p[0]['extract']), [l for l in p[0]['extract'].split('\n') if l.startswith('==')][:4]) if p else [x['title'] for x in q['search']])
except Exception as e:
    print('      veio de outro jeito:', type(e).__name__, open('/tmp/w.json', errors='replace').read(300))
PY
done
exit $R
