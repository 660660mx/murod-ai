import sys,os; sys.path.insert(0,'/home/claude/vid'); os.chdir('/home/claude/vid/g')
from lib import *; import lib
from script import *
W='/home/claude/vid/g/'
EXT="""(()=>{window._SF=[];addEventListener('DOMContentLoaded',()=>document.head.insertAdjacentHTML('beforeend','<style>#mTip{visibility:hidden}</style>'));const H=()=>{const s=window.STORE;if(!s||s._h)return;s._h=1;const o=s.sfx;s.sfx=k=>{_SF.push([Date.now()/1000,k]);return o(k)}};setInterval(H,50);const R=window.RING;window.RING=(x,y)=>{_SF.push([Date.now()/1000,'tap']);R(x,y)};
window.HI=(s,p=8)=>{let d=document.getElementById('_h');if(!s){if(d){d.style.opacity=0;setTimeout(()=>d.remove(),260)}return}const L=typeof s==='string'?[...document.querySelectorAll(s)].filter(e=>e.getBoundingClientRect().width):[s];if(!L.length){console.log('tap HI yoʻq '+s);return}let a=1e9,b=1e9,c=-1e9,e=-1e9;for(const x of L){const r=x.getBoundingClientRect();a=Math.min(a,r.left);b=Math.min(b,r.top);c=Math.max(c,r.right);e=Math.max(e,r.bottom)}a=Math.max(3,a-p);b=Math.max(3,b-p);c=Math.min(innerWidth-3,c+p);e=Math.min(innerHeight-3,e+p);if(!d){d=document.createElement('div');d.id='_h';d.style.cssText='position:fixed;z-index:2147483600;border:3px solid #ffc83d;border-radius:18px;box-shadow:0 0 0 4000px rgba(0,0,0,.5),0 0 22px #ffc83daa;pointer-events:none;transition:all .4s cubic-bezier(.3,.8,.3,1);opacity:0';document.documentElement.append(d);d.style.left=a-14+'px';d.style.top=b-14+'px';d.style.width=c-a+28+'px';d.style.height=e-b+28+'px';d.offsetWidth}d.style.opacity=1;d.style.left=a+'px';d.style.top=b+'px';d.style.width=c-a+'px';d.style.height=e-b+'px'};
window.SCR=async(sel,y,ms=900)=>{const e=document.querySelector(sel);if(!e)return console.log('tap SCR yoʻq '+sel);const a=e.scrollTop,t0=performance.now();for(;;){const k=Math.min(1,(performance.now()-t0)/ms),z=k<.5?2*k*k:1-(2-2*k)**2/2;e.scrollTop=a+(y-a)*z;if(k>=1)break;await new Promise(requestAnimationFrame)}};
window.TYPE=async(s,x,ms=70)=>{const e=document.querySelector(s);if(!e)return console.log('tap TYPE yoʻq '+s);e.focus();for(const c of x){e.value+=c;e.dispatchEvent(new Event('input',{bubbles:true}));await new Promise(r=>setTimeout(r,ms))}}})()"""
# kamera: tik kadr, yuz katta
INIT=lib.INIT.replace("k.width=640;k.height=640","k.width=540;k.height=720").replace("x.translate(320,320);x.scale(2.6,2.6);x.filter='blur(14px) brightness(.8)'","x.translate(270,360);x.scale(3,3);x.filter='blur(14px) brightness(.75)'").replace("x.translate(320+Math.sin(t*.9)*9,325+Math.sin(t*1.7)*6)","x.translate(270+Math.sin(t*.9)*11,360+Math.sin(t*1.7)*8)").replace("const z=1.12+","const z=1.72+").replace("x.roundRect(-140,-140,280,280,60)","x.roundRect(-141,-141,282,282,70)")
INIT=INIT.replace("k.width=540;k.height=720","k.width=390;k.height=520").replace("const f=()=>{","const B=document.createElement('canvas');B.width=390;B.height=520;{const y=B.getContext('2d');y.translate(195,260);y.scale(2.2,2.2);y.filter='blur(10px) brightness(.75)';y.drawImage(i,-144,-144)}const f=()=>{",1)
i0=INIT.index("x.save();x.translate(270,360);x.scale(3,3)"); i1=INIT.index("x.restore();",i0)+len("x.restore();"); INIT=INIT[:i0]+"x.drawImage(B,0,0);"+INIT[i1:]
INIT=INIT.replace("x.translate(270+","x.translate(195+").replace(",360+Math.sin(t*1.7)*8)",",260+Math.sin(t*1.7)*6)").replace("const z=1.72+","const z=1.25+").replace("setInterval(f,80)","setInterval(f,83)")
assert 'z=1.25' in INIT and 'x.drawImage(B,0,0)' in INIT and 1 or 'k.width=540'
class Rec2(Rec):
    def start(s): s.p.evaluate("window._SF=[];0"); s.ev=[]; s.au=[]; s.sh0=[]; super().start()
    def skip(s,js,ms=15000,pad=900):
        a=time.time()
        try: s.p.wait_for_function(js,timeout=ms)
        except Exception as e: print('  SKIP kutdi:',js[:90])
        s.p.wait_for_timeout(pad); g=time.time()-a; L=[x for x in s.f if x[0]<a]; last=[x for x in s.f if x[0]>=a][-1:]; s.f=[(t+g,d) for t,d in L]+[(a+g,d) for _,d in last]; s.t0+=g; s.sh0.append((a,g))
    def say(s,k,t=None): s.au.append([time.time()-s.t0 if t is None else t,k])
    def done(s,name,dur):
        s.at(dur); sf=s.p.evaluate("window._SF||[]"); out=[]
        for t,k in sf:
            for a,g in s.sh0:
                if t<a: t+=g
            if t-s.t0>=0: out.append([round(t-s.t0,3),k])
        s.stop('c/'+name,dur); json.dump({'dur':dur,'au':s.au,'sf':out},open(f'c/{name}.json','w'))
lib.W=W
