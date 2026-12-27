import json,time,base64,os,subprocess,hmac,hashlib,urllib.parse
U='http://localhost:8791/'; TK='777:SINOV'; W='/home/claude/vid/'; D=json.load(open(W+'dur.json')) if os.path.exists(W+'dur.json') else {}
INIT="""(()=>{const I=()=>{if(document.getElementById('_t'))return;const s=document.createElement('style');s.id='_t';s.textContent='._r{position:fixed;z-index:2147483647;width:58px;height:58px;margin:-29px 0 0 -29px;border-radius:50%;background:rgba(255,255,255,.38);border:3px solid #fff;box-shadow:0 0 0 2px rgba(0,0,0,.35);pointer-events:none;animation:_r .75s ease-out both}@keyframes _r{0%{transform:scale(1.5);opacity:0}30%{transform:scale(.8);opacity:1}55%{transform:scale(.92);opacity:1}100%{transform:scale(1.35);opacity:0}}';document.documentElement.append(s)};navigator.share=()=>Promise.resolve();window.RING=(x,y)=>{I();const d=document.createElement('div');d.className='_r';d.style.left=x+'px';d.style.top=y+'px';document.documentElement.append(d);setTimeout(()=>d.remove(),800)};window.TAPS=async s=>{const e=typeof s==='string'?[...document.querySelectorAll(s)].find(x=>x.getBoundingClientRect().width):s;if(!e){console.log('tap yoʻq '+s);return 0}const r=e.getBoundingClientRect();RING(r.x+Math.min(r.width/2,s.startsWith?.('[data-c')?22:1e3),r.y+r.height/2);await new Promise(f=>setTimeout(f,260));e.click();return 1};
const av=window.AVK;if(av){navigator.mediaDevices.getUserMedia=async c=>{const s=new MediaStream();if(c.audio){const a=new AudioContext(),g=a.createGain();g.gain.value=0;const o=a.createOscillator();o.connect(g);const d=a.createMediaStreamDestination();g.connect(d);o.start();s.addTrack(d.stream.getAudioTracks()[0])}if(c.video){const k=document.createElement('canvas');k.width=640;k.height=640;const x=k.getContext('2d'),i=new Image();i.src='/img/av/'+av+'.webp';await i.decode();const f=()=>{const t=performance.now()/1000+av;x.save();x.translate(320,320);x.scale(2.6,2.6);x.filter='blur(14px) brightness(.8)';x.drawImage(i,-144,-144);x.restore();x.save();x.translate(320+Math.sin(t*.9)*9,325+Math.sin(t*1.7)*6);x.rotate(Math.sin(t*.8)*.025);const z=1.12+Math.sin(t*.5)*.03;x.scale(z,z);x.beginPath();x.roundRect(-140,-140,280,280,60);x.clip();x.drawImage(i,-144,-144);x.restore()};f();setInterval(f,80);s.addTrack(k.captureStream(12).getVideoTracks()[0])}return s}}})()"""
class Rec:
    """sahifani kadrma-kadr yozadi: CDP screencast → 30 fps mp4"""
    def __init__(s,page): s.p=page; s.c=page.context.new_cdp_session(page); s.f=None; s.c.on('Page.screencastFrame',s.fr)
    def fr(s,e):
        try: s.c.send('Page.screencastFrameAck',{'sessionId':e['sessionId']})
        except Exception: pass
        if s.f is not None: s.f.append((e['metadata']['timestamp'],e['data']))
    def start(s):
        s.f=[]; s.c.send('Page.startScreencast',{'format':'jpeg','quality':92,'everyNthFrame':1}); s.t0=time.time()
    def at(s,t):
        d=(s.t0+t-time.time())*1000
        if d>0: s.p.wait_for_timeout(d)
    def skip(s,js,ms=15000):
        a=time.time(); s.p.wait_for_function(js,timeout=ms); s.p.wait_for_timeout(1500); g=time.time()-a; s.f=[x for x in s.f if x[0]<a]+[(x[0],x[1]) for x in s.f if x[0]>=a][-1:]; s.f[-1]=(a,s.f[-1][1]); s.sh=g; s.f=[(t+g,d) for t,d in s.f]; s.t0+=g
    def stop(s,name,dur):
        s.at(dur); s.c.send('Page.stopScreencast'); F=s.f; s.f=None; o=W+name+'.mp4'; im=[base64.b64decode(x[1]) for x in F]; k=0
        import numpy as np,cv2
        h,w=cv2.imdecode(np.frombuffer(im[0],np.uint8),1).shape[:2]
        p=subprocess.Popen(['ffmpeg','-v','error','-y','-f','mjpeg','-framerate','30','-i','-','-vf','scale=trunc(iw/2)*2:trunc(ih/2)*2','-c:v','libx264','-crf','12','-preset','veryfast','-pix_fmt','yuv420p',W+name+'.t.mp4'],stdin=subprocess.PIPE)
        for i in range(round(dur*30)):
            while k+1<len(F) and F[k+1][0]<=s.t0+i/30: k+=1
            p.stdin.write(im[k])
        p.stdin.close(); p.wait(); os.replace(W+name+'.t.mp4',o); print(name,f'{w}x{h}',len(F),'kadr',dur,'s',flush=True)
def init(i,f,l):
    p={'auth_date':str(int(time.time())),'query_id':'A','user':json.dumps({'id':i,'first_name':f,'language_code':l},ensure_ascii=False)}
    s='\n'.join(f'{k}={p[k]}' for k in sorted(p)); k=hmac.new(b'WebAppData',TK.encode(),hashlib.sha256).digest(); p['hash']=hmac.new(k,s.encode(),hashlib.sha256).hexdigest(); return urllib.parse.urlencode(p)
