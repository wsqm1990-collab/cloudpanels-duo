# O dicionário dos livros

`assets/livros/palavras.dic` é o Dicionário Aberto, com as palavras na grafia de hoje. Estes programas o fazem, e não vão no aplicativo.

De onde ele vem:

- `xmls.zip`, em [ambs/Dicionario-Aberto](https://github.com/ambs/Dicionario-Aberto) (`Resources/`): o *Novo Diccionário da Língua Portuguesa*, de Cândido de Figueiredo, 1913. Creative Commons Atribuição-CompartilhaIgual 2.5 Portugal. O `palavras.dic` fica sob a mesma licença.
- [datasets-br/unitex-pt-br](https://github.com/datasets-br/unitex-pt-br): as palavras de hoje e as formas delas. Só para conferir a grafia. Nada dali vai no aplicativo.

Como fazer, numa pasta com `xml/xmls/*.xml` e `unitex/`:

```sh
export DIC=/essa/pasta
python3 formas.py     # todas as formas das palavras de hoje
python3 curta.py      # as que não têm hífen
python3 gera.py       # os verbetes, na grafia de hoje, com o que está em mais.py
python3 grava.py ../../assets/livros/palavras.dic 32768
```

Uma palavra só muda para outra que existe hoje (`moderno.py`). Quando nenhuma existe, só muda o que é certo: `ph` vira `f`, `ll` vira `l`.
