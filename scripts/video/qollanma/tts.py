import sys,os,asyncio,json,subprocess,certifi,wave
certifi.where=lambda: os.path.expanduser('~/.ccr/ca-bundle.crt')
from script import *
AF='silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-16:TP=-1.5,aresample=48000'
dur=lambda f: float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f]))
def fin(i,o,pre=''): subprocess.run(['ffmpeg','-v','error','-y','-i',i,'-af',pre+AF,'-ac','1',o],check=True)
def items(l):
    k=LI[l]; r=[(f'{s[0]}_{i}','n',x[k]) for s in SC for i,x in enumerate(s[3])]
    return r+[(f't{i}','u',x) for i,x in enumerate(TEACH[l])]+[('s1','u',SAY[l]['s1']),('s2','u',SAY[l]['s2']),('o1','o',SAY[l]['o1'])]
async def uz():
    import edge_tts; bad=0
    for key,w,t in items('uz'):
        f=f'v/uz_{key}'
        if os.path.exists(f+'.wav') and os.path.exists(f+'.txt') and open(f+'.txt').read()==t: continue
        while True:
            try: await asyncio.wait_for(edge_tts.Communicate(t,'uz-UZ-SardorNeural' if w=='u' else 'uz-UZ-MadinaNeural',rate='+5%' if w=='n' else '-5%').save(f+'.mp3'),20); break
            except Exception as e:
                bad+=1; print('qayta',key,type(e).__name__,flush=True)
                if bad>150: raise
                await asyncio.sleep(12)
        fin(f+'.mp3',f+'.wav','asetrate=24000*1.17,aresample=24000,' if w=='o' else ''); open(f+'.txt','w').write(t)
def pip(l):
    from piper import PiperVoice,SynthesisConfig
    P=lambda n: PiperVoice.load(f'../m/vits-piper-{n}/{n}.onnx'); N,U=((P('ru_RU-dmitri-medium'),P('ru_RU-denis-medium')) if l=='ru' else (P('en_US-ljspeech-medium'),P('en_US-joe-medium')))
    for key,w,t in items(l):
        i=f'v/{l}_{key}_r.wav'; W=wave.open(i,'wb'); (U if w=='u' else N).synthesize_wav(t,W,syn_config=SynthesisConfig(length_scale=.95 if w=='n' else 1.1)); r=W.getframerate(); W.close(); fin(i,f'v/{l}_{key}.wav',f'asetrate={r}*1.2,aresample={r},' if w=='o' else '')
for l in sys.argv[1:]:
    asyncio.run(uz()) if l=='uz' else pip(l)
    D={k:dur(f'v/{l}_{k}.wav') for k,_,_ in items(l)}; json.dump(D,open(f'{l}.json','w')); print(l,round(sum(v for k,v in D.items() if '_' in k),1),'s',flush=True)
