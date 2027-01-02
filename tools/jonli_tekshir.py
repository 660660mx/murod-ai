# Jonli server oʻyinchilarga aynan shu koddagi versiyani tarqatayaptimi? Har push dan keyin: python3 tools/jonli_tekshir.py
import json,subprocess,re,sys,hashlib,concurrent.futures as F
U='https://go108.murodjon108.workers.dev'
def g(p):return subprocess.run(['curl','-s','-L','--max-time','40',p if p.startswith('http') else U+p],capture_output=True).stdout
L=json.loads(subprocess.run(['node','-e',"console.log(JSON.stringify(require('./scripts/ota.js')()))"],capture_output=True,text=True).stdout);d=json.loads(g('/ota.json'));c=g('/js/config.js').decode();v=re.search(r' v: "([^"]*)"',c).group(1)
print('kodda',L['v'],'| serverda',d['v'],'| oʻyinchilarga',v);ok=L['v']==d['v']==v
m=json.loads(g(f'/api/ota?v={v}&b=204&p=1')).get('man',[]);print('roʻyxat',len(m),'fayl')
if ok:
    X=[x for x in m if re.search(r'\.(js|css|html)$',x['file_name'])]
    with F.ThreadPoolExecutor(8) as T:B=[x['file_name'] for x,b in zip(X,T.map(lambda x:g(x['download_url']),X)) if hashlib.sha256(b).hexdigest()!=x['file_hash']]
    print(len(X),'kod fayli yuklab tekshirildi, buzuq:',B);ok=not B and len(m)>300
print('YAXSHI' if ok else 'XATO: yangilanish oʻyinchilarga yetmaydi');sys.exit(0 if ok else 1)
