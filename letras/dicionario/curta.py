import pickle
from ler import DIC
f = pickle.load(open(DIC + '/formas.pickle', 'rb'))
g = {k: v for k, v in f.items() if '-' not in k}
print(len(g))
pickle.dump(g, open(DIC + '/simples.pickle', 'wb'))
