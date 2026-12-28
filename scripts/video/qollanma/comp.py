import html,numpy as np,wave
from lib2 import *; import mock2
from playwright.sync_api import sync_playwright
l=sys.argv[1]; K=LI[l]; D=json.load(open(l+'.json')); GAP=.34; ST=sys.argv[2:] ; CSS=mock2.CSS
IDS=[s[0] for s in SC]; TT={s[0]:s for s in SC}
UI={'uz':dict(hi='Toʻliq qoʻllanma',s='0 dan 100% gacha',b='{n}-bob',go='🃏 Oʻynash',gs='Tugma videoning tagida',ft='18+ · Oʻyindagi soʻm(bit) va yulduz pulga almashtirilmaydi',fx=['Kuchli kartalar','+1 va navbat oʻtadi','+2 yoki 7 bilan javob','+4 karta!','Oʻzingiz yopasiz','Yoʻnalish oʻzgaradi','Keyingisi oʻtkaziladi','Turni siz tanlaysiz']),'ru':dict(hi='Полная инструкция',s='С нуля до 100%',b='Глава {n}',go='🃏 Играть',gs='Кнопка под этим видео',ft='18+ · Игровые сум(bit) и звёзды не обмениваются на деньги',fx=['Сильные карты','+1 и пропуск хода','+2 или ответ семёркой','+4 карты!','Закройте сами','Меняет направление','Следующий пропускает','Масть выбираете вы']),'en':dict(hi='Full guide',s='From 0 to 100%',b='Chapter {n}',go='🃏 Play',gs='The button is below this video',ft='18+ · In-game soʻm(bit) and stars cannot be exchanged for money',fx=['Power cards','+1 and turn lost','+2 or answer with a 7','+4 cards!','Cover it yourself','Reverses direction','Next player skipped','You choose the suit'])}[l]
BG="background:radial-gradient(120% 70% at 50% 20%,#0d5b51,#052f2b 70%)"
def frame(ch,t):
    dots=''.join(f'<i style="background:{"#f0b93a" if i<=ch else "#ffffff2e"}"></i>' for i in range(1,9))
    return f"""<!doctype html><meta charset=utf8><style>{CSS}*{{margin:0;box-sizing:border-box}}html,body{{background:transparent;width:1080px;height:1920px;overflow:hidden}}svg{{position:absolute;inset:0}}.d{{position:absolute;top:52px;left:220px;width:640px;display:flex;gap:9px}}.d i{{flex:1;height:7px;border-radius:4px}}.c{{position:absolute;top:76px;width:100%;text-align:center;font:600 32px Onest;color:#cfe0da}}h1{{position:absolute;top:124px;left:36px;right:36px;text-align:center;font:66px/1.15 'Yeseva One';color:#f0b93a;white-space:nowrap}}</style><svg viewBox="0 0 1080 1920"><defs><radialGradient id=g cx=.5 cy=.2 r=.75><stop offset=0 stop-color=#0d5b51 /><stop offset=1 stop-color=#052f2b /></radialGradient><mask id=m><rect width=1080 height=1920 fill=#fff /><rect x=220 y=232 width=640 height=1350 rx=50 fill=#000 /></mask></defs><rect width=1080 height=1920 fill=url(#g) mask=url(#m) /><rect x=213 y=225 width=654 height=1364 rx=57 fill=none stroke=#021513 stroke-width=15 /><rect x=205 y=217 width=670 height=1380 rx=65 fill=none stroke=#f0b93a55 stroke-width=3 /></svg><div class=d>{dots}</div><div class=c>{UI['b'].format(n=ch)} · {CH[ch][K]}</div><h1 id=h>{html.escape(t)}</h1><script>const h=document.getElementById('h');let z=66;while(h.scrollWidth>h.clientWidth&&z>34)h.style.fontSize=(z-=2)+'px'</script>"""
def cap(t,who=''): return f"""<!doctype html><meta charset=utf8><style>{CSS}*{{margin:0;box-sizing:border-box}}html,body{{background:transparent;width:1080px;height:270px;overflow:hidden;display:grid;place-items:center}}p{{max-width:1000px;text-align:center;font:600 45px/1.28 Onest,'Noto Color Emoji';color:{'#ffd66b' if who=='u' else '#ff9d8f' if who=='o' else '#fff'};text-wrap:balance;text-shadow:0 2px 8px #000a}}</style><p id=p>{'🎙 «' if who else ''}{html.escape(t)}{'»' if who else ''}</p><script>const p=document.getElementById('p');let z=45;while(p.offsetHeight>236&&z>30)p.style.fontSize=(z-=2)+'px'</script>"""
HEAD=f"<!doctype html><meta charset=utf8><base href='http://localhost:8791/'><style>{CSS}*{{margin:0;box-sizing:border-box}}body{{width:540px;height:960px;overflow:hidden;{BG};color:#f6eedd;font-family:Onest,'Noto Color Emoji';text-align:center}}"
def full(kind):
    cards=''.join(f'<img src="/img/{c}.webp" style="--r:{r}deg;--x:{x}px;animation-delay:{.15+i*.12}s">' for i,(c,r,x) in enumerate((('ks',-18,-122),('qh',-6,-42),('jd',6,42),('kc',18,122))))
    body=f'<div class=t>108 (101)<br>Card club</div><div class=s><b>{UI["hi"]}</b><br>{UI["s"]}</div>' if kind=='intro' else f'<div class=t style="font-size:50px">108 (101) Card club</div><div class=b>{UI["go"]}</div><div class=s style="font-size:21px">{UI["gs"]}</div>'
    return HEAD+f""".c{{position:absolute;top:{190 if kind=='intro' else 130}px;left:50%;width:0;height:0}}.c img{{position:absolute;width:150px;left:-75px;top:0;border-radius:12px;box-shadow:0 10px 26px #0007;transform:translateX(var(--x)) rotate(var(--r));animation:c .6s cubic-bezier(.2,.9,.3,1.2) both}}@keyframes c{{from{{transform:translate(0,240px) rotate(0);opacity:0}}}}.t{{position:absolute;top:{465 if kind=='intro' else 420}px;width:100%;font:74px/1.08 'Yeseva One';color:#f0b93a;animation:u .6s .55s both}}.s{{position:absolute;top:{645 if kind=='intro' else 630}px;width:100%;font-size:30px;line-height:1.4;animation:u .6s .8s both}}@keyframes u{{from{{opacity:0;transform:translateY(26px)}}}}.b{{position:absolute;top:525px;left:120px;width:300px;border-radius:20px;background:#b8202e;padding:20px;font-size:29px;font-weight:700;color:#fff;animation:u .5s .8s both,pp 1s 1.4s infinite alternate}}@keyframes pp{{to{{transform:scale(1.06)}}}}.ft{{position:absolute;bottom:24px;left:40px;right:40px;font-size:15px;color:#cfe0da}}</style><div class=c>{cards}</div>{body}<div class=ft>{UI['ft']}</div>"""
def spec(C):
    CC=['','6c','7d','ks','8h','ts','ac','qh']; BAD=['','+1','+2','+4','↺','⇄','⏭','♠♥♣♦']
    st=''.join(f'<div class=st id=s{i}>'+(f'<div class=ci>{C[CC[i]]}</div><b class=g>{BAD[i]}</b>' if i else '<div class=fan>'+''.join(f'<div class=fi style="--r:{r}deg;--x:{x}px">{C[c]}</div>' for c,r,x in (('6c',-24,-150),('7d',-14,-90),('ks',-5,-30),('8h',5,30),('ac',14,90),('qh',24,150)))+'</div>')+f'<h2>{UI["fx"][i]}</h2></div>' for i in range(8))
    return HEAD.replace('<style>','<link rel=stylesheet href=css/app.css><style>',1)+f"""html,body{{position:static}}.st{{position:absolute;inset:0;opacity:0;transform:translateX(120px);transition:all .38s cubic-bezier(.2,.8,.3,1)}}.st.on{{opacity:1;transform:none}}.st.off{{opacity:0;transform:translateX(-120px)}}.ci{{--w:250px;position:absolute;top:150px;left:145px;width:250px;animation:fl 2.4s infinite alternate ease-in-out}}@keyframes fl{{from{{transform:rotate(-3deg)}}to{{transform:rotate(3deg) translateY(-10px)}}}}.g{{position:absolute;top:118px;left:338px;min-width:110px;padding:8px 18px;border-radius:44px;background:#b8202e;color:#fff;font:700 50px/1.25 Onest,'Noto Color Emoji';box-shadow:0 8px 24px #0008}}#s7 .g{{left:250px;font-size:42px;background:#fff6e3;color:#231815}}h2{{position:absolute;top:592px;left:24px;right:24px;font:46px/1.15 'Yeseva One';color:#f0b93a}}.fan{{position:absolute;top:210px;left:50%}}.fi{{--w:140px;position:absolute;width:140px;left:-70px;transform:translateX(var(--x)) rotate(var(--r))}}</style>{st}<script>window.step=i=>document.querySelectorAll('.st').forEach((e,k)=>{{e.classList.toggle('on',k===i);e.classList.toggle('off',k<i)}})</script>"""
def chap(ch): return HEAD+f""".n{{position:absolute;top:330px;width:100%;font:600 30px Onest;color:#cfe0da}}h1{{position:absolute;top:380px;left:20px;right:20px;font:64px/1.1 'Yeseva One';color:#f0b93a}}.l{{position:absolute;top:560px;left:200px;width:140px;height:4px;border-radius:3px;background:#f0b93a}}.x{{position:absolute;font-size:150px;opacity:.07}}</style><span class=x style="top:120px;left:40px">♠</span><span class=x style="top:640px;left:60px">♣</span><span class=x style="top:150px;right:40px">♥</span><span class=x style="top:660px;right:50px">♦</span><div class=n>{UI['b'].format(n=ch)}</div><h1>{CH[ch][K]}</h1><div class=l style="top:{560 if len(CH[ch][K])>15 else 490}px"></div>"""
def lay(id):
    t=.32; r=[]
    for i in range(len(TT[id][3])): r.append(t); t+=D[f'{id}_{i}']+GAP
    return r,t+.12
ENC=['-c:v','libx264','-crf','23','-preset','fast','-pix_fmt','yuv420p','-r','30','-video_track_timescale','30000','-threads','2']
todo=[i for i in IDS if not ST or i in ST]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); q=b.new_page(viewport={'width':1080,'height':1920}); c=b.new_page(viewport={'width':1080,'height':270})
    for s in SC:
        if s[0] not in todo: continue
        if s[1]and s[0]!='spec': q.set_content(frame(s[1],s[2][K])); q.wait_for_timeout(90); q.evaluate('document.fonts.ready'); q.screenshot(path=f'c/{l}_{s[0]}_f.png',omit_background=True)
        for i,x in enumerate(s[3]): c.set_content(cap(x[K])); c.wait_for_timeout(40); c.evaluate('document.fonts.ready'); c.screenshot(path=f'c/{l}_{s[0]}_{i}_c.png',omit_background=True)
    for k,(t,w) in {**{f't{i}':(x,'u') for i,x in enumerate(TEACH[l])},'s1':(SAY[l]['s1'],'u'),'s2':(SAY[l]['s2'],'u'),'o1':(SAY[l]['o1'],'o')}.items(): c.set_content(cap(t,w)); c.wait_for_timeout(40); c.evaluate('document.fonts.ready'); c.screenshot(path=f'c/{l}_{k}_c.png',omit_background=True)
    b.close(); b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--force-device-scale-factor=2'])
    def pg(h): q=b.new_context(viewport={'width':540,'height':960}).new_page(); q.goto(U+'privacy'); q.set_content(h); q.evaluate('document.fonts.ready'); q.wait_for_timeout(350); return q
    for ch in CH:
        if not os.path.exists(f'c/{l}_ch{ch}_o.mp4') or not ST:
            q=pg(chap(ch)); q.screenshot(path=f'c/{l}_ch{ch}.png'); q.context.close(); subprocess.run(['ffmpeg','-v','error','-y','-framerate','30','-i',f'c/{l}_ch{ch}.png','-vf','format=yuv420p,loop=-1:1,trim=duration=1.3,fade=in:0:7,fade=out:33:6',*ENC,f'c/{l}_ch{ch}_o.mp4'],check=True)
    if 'spec' in todo:
        q=b.new_page(); q.goto(U); q.wait_for_function('self.CARDS'); CARDS=q.evaluate("Object.fromEntries([['6c',18],['7d',28],['ks',7],['8h',11],['ts',4],['ac',26],['qh',15]].map(([k,c])=>[k,CARDS.card(c)]))"); q.close()
    for s in ('intro','outro','spec'):
        if s not in todo: continue
        q=pg(spec(CARDS) if s=='spec' else full(s)); q.evaluate("window._SF=[];0"); R=Rec2(q); T,E=lay(s)
        if s=='spec':
            R.start()
            for i,t in enumerate(T): R.at(t-.12); q.evaluate(f"step({i});_SF.push([Date.now()/1000,'play']);0")
        else: q.evaluate("document.getAnimations().forEach(a=>{a.pause();a.currentTime=0})"); R.start(); q.evaluate("document.getAnimations().forEach(a=>a.play())")
        R.done(f'{l}_{s}',E+(1.2 if s=='outro' else 0)); q.context.close()
    b.close()
dur=lambda f: float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f]))
def tl(id):
    J=json.load(open(f'c/{l}_{id}.json')); T,E=lay(id); A=[]   # [boshlanish, tugash, wav, caption]
    keys={k for _,k in J['au']}; spec_=id in('voice','other')
    if not spec_:
        for i,t in enumerate(T): A.append([t,D[f'{id}_{i}'],f'{id}_{i}'])
    A+=[[t,D[k],k] for t,k in J['au']]; A.sort(); return J,A
for id in todo:
    J,A=tl(id); s=TT[id]; fullp=s[1]==0 or id=='spec'; y=1640
    inp=['-i',f'c/{l}_{id}.mp4']+([] if fullp else ['-i',f'c/{l}_{id}_f.png']); fc='[0]scale=1080:1920[b0]' if fullp else '[0]scale=640:1350:flags=lanczos,pad=1080:1920:220:232[a];[a][1]overlay=eof_action=repeat[b0]'; n=1 if fullp else 2
    for i,(t,d,k) in enumerate(A):
        inp+=['-i',f'c/{l}_{k}_c.png']; e=min(t+d+.3,A[i+1][0]-.02) if i+1<len(A) else 99; fc+=f";[b{i}][{n+i}]overlay=0:{y}:eof_action=repeat:enable='between(t,{t-.05:.2f},{e:.2f})'[b{i+1}]"
    if id=='movie': fc+=f";[b{len(A)}]drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf:text='Film\\: Big Buck Bunny, © Blender Foundation, CC BY 3.0':fontsize=22:fontcolor=white@0.75:x=(w-tw)/2:y=1890[v]"
    else: fc+=f';[b{len(A)}]null[v]'
    subprocess.run(['ffmpeg','-v','error','-y',*inp,'-filter_complex',fc+';[v]format=yuv420p[z]','-map','[z]',*ENC,f'c/{l}_{id}_o.t.mp4'],check=True); os.replace(f'c/{l}_{id}_o.t.mp4',f'c/{l}_{id}_o.mp4'); print(id,end=' ',flush=True)
# ---- ovoz ----
SR=48000; seqs=[]; t=0; prev=0; L=[]
for s in SC:
    if s[1] and s[1]!=prev: f=f'c/{l}_ch{s[1]}_o.mp4'; L.append(f); seqs.append(('ch',s[1],t)); t+=dur(f); prev=s[1]
    f=f'c/{l}_{s[0]}_o.mp4'; L.append(f); seqs.append((s[0],0,t)); t+=dur(f)
N=int(t*SR); vo=np.zeros(N,np.float32); fx=np.zeros(N,np.float32); bed=np.zeros(N,np.float32); rng=np.random.default_rng(5)
def add(B,a,at,g=1):
    i=int(at*SR)
    if i<0 or i>=N: return
    m=min(len(a),N-i); B[i:i+m]+=a[:m]*g
def wav(f): w=wave.open(f); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
def tone(f,d,dl=0): z=np.arange(int((d+dl)*SR))/SR; y=np.sin(2*np.pi*f*(z-dl))*np.exp(-5*(z-dl)/d); y[z<dl]=0; return (y*np.minimum(1,np.maximum(0,z-dl)*300)).astype(np.float32)
def mixs(*a): n=max(map(len,a)); o=np.zeros(n,np.float32); [o.__setitem__(slice(0,len(x)),o[:len(x)]+x) for x in a]; return o
def hiss(d,lo): n=int(d*SR); x=rng.standard_normal(n).astype(np.float32); k=max(1,int(SR/lo/6)); x=np.convolve(x,np.ones(k)/k,'same')*k**.5; return (x*np.exp(-np.arange(n)/n*5)).astype(np.float32)
FXS={'tap':tone(1250,.04)*.16+0,'play':mixs(hiss(.07,2600)*.13,hiss(.06,320)*.1),'take':hiss(.11,3800)*.09,'bad':mixs(tone(190,.16),tone(150,.22,.11))*.16,'say':mixs(tone(660,.12),tone(990,.18,.1))*.13,'turn':tone(740,.14)*.05,'win':mixs(*[tone(f,.35,i*.12) for i,f in enumerate((523,659,784,1047))])*.14,'lose':mixs(*[tone(f,.35,i*.16) for i,f in enumerate((392,330,262))])*.12}
music_at=None
for id,ch,at in seqs:
    if id=='ch': add(fx,mixs(tone(392,.5),tone(523,.6,.12),tone(784,.8,.24))*.12,at+.1); continue
    J,A=tl(id)
    for x,d,k in A: add(vo,wav(f'v/{l}_{k}.wav'),at+x)
    last={}
    for x,k in J['sf']:
        if k in FXS and x-last.get(k,-9)>.12: add(fx,FXS[k],at+x); last[k]=x
    if id=='movie':
        T,_=lay('movie'); subprocess.run(['ffmpeg','-v','error','-y','-i','../f/bird.mp4','-ac','1','-ar','48000','/tmp/bird.wav'],check=True); a=wav('/tmp/bird.wav'); m=int((dur(f'c/{l}_movie_o.mp4')-T[2]+.1)*SR); add(fx,a[:m]*np.linspace(1,.8,min(m,len(a[:m]))),at+T[2]-.1,.3)
    if id=='music': music_at=(at,at+dur(f'c/{l}_music_o.mp4'))
# fon musiqasi: toʻrt xil akkord yoʻli, har bobda almashadi
PR=[[(57,60,64,69),(53,57,60,65),(48,55,60,64),(55,59,62,67)],[(50,57,62,65),(55,58,62,67),(48,55,58,64),(53,57,60,65)],[(52,59,64,67),(48,55,60,64),(55,59,62,67),(50,57,62,66)]]
pl={}
def note(m,d,g):
    k=(m,d)
    if k not in pl: f=440*2**((m-69)/12); z=np.arange(int(d*SR))/SR; pl[k]=((np.sin(2*np.pi*f*z)+.4*np.sin(4*np.pi*f*z)*np.exp(-5*z)+.15*np.sin(6*np.pi*f*z)*np.exp(-9*z))*np.exp(-2.6*z)*np.minimum(1,z*160)).astype(np.float32)
    return pl[k]*g
sh=hiss(.05,5200); T0=0.; k=0; cur=0; q=[(a,c) for i,c,a in seqs if i=='ch']; BT=.3
while T0<t-2:
    while q and T0>=q[0][0]: cur=q.pop(0)[1]
    P=PR[cur%3]; c=P[(k//16)%4]; loud=music_at and music_at[0]+.8<T0<music_at[1]; G=2.1 if loud else 1
    if k%16 in (0,3,4,6,8,10,11,14): add(bed,note(c[[0,2,1,3,2,1,3,2][(k//2)%8]]+12,1.4,.02*G),T0)
    if k%8==0: add(bed,note(c[0]-12,1.6,.034*G),T0)
    if k%4==2: add(bed,sh,T0,.006*G)
    T0+=BT; k+=1
env=np.convolve(np.abs(vo[::480]),np.ones(30)/30,'same'); duck=np.interp(np.arange(N),np.arange(len(env))*480,1-.45*np.minimum(1,env*18)).astype(np.float32); fo=np.ones(N,np.float32); fo[-SR*2:]=np.linspace(1,0,SR*2)
mix=np.tanh(vo*.95+fx*.9+bed*duck*1.25*fo); w=wave.open(f'c/{l}.wav','w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(mix,-1,1)*32000).astype(np.int16).tobytes()); w.close()
open(f'c/{l}.txt','w').write(''.join(f"file '{f[2:]}'\n" for f in L)); subprocess.run(['ffmpeg','-v','error','-y','-f','concat','-i',f'c/{l}.txt','-i',f'c/{l}.wav','-map','0:v','-map','1:a','-c:v','copy','-c:a','aac','-b:a','112k','-movflags','+faststart',f'out/{l}.mp4'],check=True)
subprocess.run(['ffmpeg','-v','error','-y','-ss','3','-i',f'out/{l}.mp4','-frames:v','1','-vf','scale=180:320',f'out/{l}.jpg'],check=True); print('\n',l,round(t,1),'s',os.path.getsize(f'out/{l}.mp4')/1e6,'MB')
