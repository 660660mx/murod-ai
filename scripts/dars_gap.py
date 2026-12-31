# Oʻzbekcha darslar ovozi: Gapiring Large (gapi.uz, modeli CC BY 4.0), erkak ovozi m1. Har gap uch xil aytiladi, eng bir tekisi tanlanadi.
# python3 scripts/dars_gap.py MODEL_PAPKASI CHIQISH_PAPKASI
import sys,os,json,subprocess,wave,re,numpy as np
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..'); os.chdir(R)
from gapiring import Gapiring
MODEL,OUT=sys.argv[1:3]; os.makedirs(OUT,exist_ok=True); t=Gapiring(path=MODEL,threads=2)
S=json.loads(subprocess.check_output(['node','-e','global.self=global;require("./www/js/darslar.js");const o={};for(const k in DARS23.D)DARS23.D[k].s.forEach((s,i)=>{o[k+"_"+i]=s[0][0]});for(const k in DARS23.G)DARS23.G[k].forEach((s,i)=>{o["g_"+k+"_"+i]=s[0]});import("./server/src/robo.js").then(R=>{for(const [k,,a] of R.KB)if(!a.some(x=>/\\{\\w\\}/.test(x)))o["kb_"+k]=a[0];console.log(JSON.stringify(o))})']))
fix=lambda x: re.sub(r'\s+',' ',re.sub(r'[🤖🃏💻📲👤✍️🚩⏪📊📤🏆⭐«»]','',x.replace('ʻ',"'").replace('ʼ',"'").replace('1 ta qoldi!','bitta qoldi').replace('1 bosish','bir bosish').replace('SMM','es-em-em').replace('SMS','es-em-es').replace('IQ','ay-kyu').replace('→',','))).strip()
def tik(a): # ovoz balandligi (Hz), oʻrtacha
    x=a[:len(a)//3*3].reshape(-1,3).mean(1); F=[]
    e=np.array([np.sqrt((x[i:i+320]**2).mean()) for i in range(0,len(x)-640,160)]); m=np.quantile(e,.9)*.35
    for n,i in enumerate(range(0,len(x)-640,160)):
        if e[n]<m: continue
        s=x[i:i+640]-x[i:i+640].mean(); c=np.correlate(s,s,'full')[639:]; c=c/(c[0]+1e-9); k=int(np.argmax(c[24:115]))+24
        if c[k]>.55: F.append(8000/k)
    return float(np.median(F)) if len(F)>8 else 0
man=lambda k:('serious' if k.startswith(('g_odob','g_buyruq')) else 'cheerful' if k.startswith(('g_salom','g_hazil','g_xayr')) else 'calm' if k.startswith('kb') else 'warm')
L=[k for k in S if not os.path.exists(f'{OUT}/{k}.json')]; print(len(L),flush=True)
for k in L:
    J=[]
    for s in range(3):
        a=np.concatenate(list(t.stream(fix(S[k]),voice='m1',role='assistant',manner=man(k),seed=11+s*7))); h=tik(a); w=wave.open(f'{OUT}/{k}_{s}.wav','wb'); w.setparams((1,2,24000,0,'NONE','')); w.writeframes((np.clip(a,-1,1)*32000).astype(np.int16).tobytes()); w.close(); J.append([h,len(a)/24000])
    json.dump({'x':fix(S[k]),'j':J},open(f'{OUT}/{k}.json','w')); print(k,[(round(h),round(d,1)) for h,d in J],flush=True)
print('TAMOM')
