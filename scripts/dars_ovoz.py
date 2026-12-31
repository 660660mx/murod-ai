# Darslar ovozi: www/js/darslar.js → server/jonli/dars/<til>/<dars>_<qadam>.mp3 (edge-tts). Matn oʻzgarsa, faqat oʻsha qadam qayta yoziladi
import asyncio,os,json,subprocess,hashlib,certifi
certifi.where=lambda: os.path.expanduser('~/.ccr/ca-bundle.crt')
import edge_tts
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..'); os.chdir(R); O='server/jonli/dars'
# oʻzbekchasi: scripts/dars_gap.py (Gapiring)
V=[('ru','ru-RU-DmitryNeural','+4%'),('en','en-US-AndrewNeural','+2%')]
S=json.loads(subprocess.check_output(['node','-e','global.self=global;require("./www/js/darslar.js");const o={};for(const k in DARS23.D)DARS23.D[k].s.forEach((s,i)=>{o[k+"_"+i]=s[0]});for(const k in DARS23.G)DARS23.G[k].forEach((s,i)=>{o["g_"+k+"_"+i]=s});import("./server/src/robo.js").then(R=>{for(const [k,,a] of R.KB)if(!a.some(x=>/\\{\\w\\}/.test(x)))o["kb_"+k]=a;console.log(JSON.stringify(o))})']))
H=O+'/matn.json'; os.makedirs(O,exist_ok=True); old=json.load(open(H)) if os.path.exists(H) else {}
import re
fix=lambda x,l:fix0(re.sub(r'[🤖🃏💻📲👤✍️🚩⏪📊📤🏆«»⭐]','',x),l)
fix0=lambda x,l:(x.replace('ʻ','‘').replace('ʼ','’').replace('SMM','es-em-em').replace('SMS','es-em-es').replace('IQ','ay-kyu').replace('VIP','vip').replace('Telegram','Telegram').replace('1 ta qoldi','bitta qoldi').replace('1 bosish','bir bosish') if l=='uz' else x.replace('1 касание','одно касание').replace('Осталась 1','осталась одна') if l=='ru' else x)
sem=asyncio.Semaphore(3)
async def bir(l,v,r,k,x):
    h=hashlib.sha1((v+r+x).encode()).hexdigest()[:10]; f=f'{O}/{l}/{k}.mp3'
    if old.get(l+k)==h and os.path.exists(f): return
    os.makedirs(f'{O}/{l}',exist_ok=True); t=f'/tmp/dv_{l}_{k}.mp3'
    async with sem:
        for n in range(30):
            try: await asyncio.wait_for(edge_tts.Communicate(fix(x,l),v,rate=r).save(t),40); break
            except Exception as e: print('qayta',l,k,type(e).__name__,flush=True); await asyncio.sleep(6)
        else: return
    subprocess.run(['ffmpeg','-v','error','-y','-i',t,'-af','silenceremove=start_periods=1:start_threshold=-48dB,areverse,silenceremove=start_periods=1:start_threshold=-48dB,areverse,loudnorm=I=-16:TP=-1.5,aresample=24000','-ac','1','-b:a','40k',f],check=True); old[l+k]=h; json.dump(old,open(H,'w'))
async def main(): await asyncio.gather(*[bir(l,v,r,k,x[i]) for i,(l,v,r) in enumerate(V,1) for k,x in S.items()]); print('tayyor',len(old))
asyncio.run(main())
