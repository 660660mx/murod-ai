import sys,subprocess,wave,numpy as np
from lib import *; import mock
from playwright.sync_api import sync_playwright
l=sys.argv[1]; ONLY=sys.argv[2].split(',') if len(sys.argv)>2 else None; d=D[l]; P=.55
C={'uz':dict(chat=('Telegramda oʻynang','Oʻrnatish shart emas'),enter=('Bir bosishda kirasiz','Roʻyxatdan oʻtish shart emas'),inst=('Ilovani oʻrnatish','Android uchun, bepul'),play=('Qanday oʻynaladi','Rangi yoki qiymati bir xil karta'),friends=('Doʻstlaringizni chaqiring','Yoki kompyuterga qarshi oʻynang'),call=('Video va ovozli qoʻngʻiroq','Oʻyindan chiqmasdan gaplashing'),fun=('Stiker, reaksiya, sovgʻa','Stolda hamma koʻradi'),voice=('Ovoz bilan boshqaring','Sozlamalar → Ovoz bilan boshqarish'),more=('Turnir va chempionat','300 bosqichli missiyalar'),hi='Onlayn karta oʻyini',go='🃏 Oʻynash',gs='Tugma videoning tagida',ft='18+ · Oʻyindagi soʻm(bit) va yulduz pulga almashtirilmaydi'),
'ru':dict(chat=('Играйте в Telegram','Установка не нужна'),enter=('Вход в одно касание','Без регистрации'),inst=('Установка приложения','Для Android, бесплатно'),play=('Как играть','Та же масть или то же достоинство'),friends=('Зовите друзей','Или играйте против компьютера'),call=('Видеозвонки и голос','Не выходя из игры'),fun=('Стикеры и подарки','Видят все за столом'),voice=('Управляйте голосом','Настройки → Голосовое управление'),more=('Турниры и чемпионаты','Миссии из 300 этапов'),hi='Карточная игра онлайн',go='🃏 Играть',gs='Кнопка под этим видео',ft='18+ · Игровые сум(bit) и звёзды не обмениваются на деньги'),
'en':dict(chat=('Play inside Telegram','Nothing to install'),enter=('One tap and you are in','No sign-up'),inst=('Install the app','For Android, free'),play=('How to play','Same suit or same rank'),friends=('Invite your friends','Or play against the computer'),call=('Video and voice calls','Without leaving the game'),fun=('Stickers, reactions, gifts','Everyone at the table sees them'),voice=('Play by voice','Settings → Voice control'),more=('Tournaments and cups','Championships and 300 mission stages'),hi='Online card game',go='🃏 Play',gs='The button is below this video',ft='18+ · In-game soʻm(bit) and stars cannot be exchanged for money')}[l]
BG="background:radial-gradient(120% 70% at 50% 20%,#0d5b51,#052f2b 70%)"
def frame(t,s): return f"""<!doctype html><meta charset=utf8><style>{mock.CSS}*{{margin:0;box-sizing:border-box}}html,body{{background:transparent;width:1080px;height:1920px;overflow:hidden}}svg{{position:absolute;inset:0}}h1{{position:absolute;top:84px;left:40px;right:40px;text-align:center;font:72px/1.1 'Yeseva One';color:#f0b93a}}p{{position:absolute;top:196px;left:40px;right:40px;text-align:center;font:500 42px Onest;color:#f6eedd}}</style>
<svg viewBox="0 0 1080 1920"><defs><radialGradient id=g cx=.5 cy=.2 r=.75><stop offset=0 stop-color=#0d5b51 /><stop offset=1 stop-color=#052f2b /></radialGradient><mask id=m><rect width=1080 height=1920 fill=#fff /><rect x=190 y=318 width=700 height=1476 rx=54 fill=#000 /></mask></defs><rect width=1080 height=1920 fill=url(#g) mask=url(#m) /><rect x=183 y=311 width=714 height=1490 rx=61 fill=none stroke=#021513 stroke-width=16 /><rect x=175 y=303 width=730 height=1506 rx=69 fill=none stroke=#f0b93a55 stroke-width=3 /></svg><h1 id=h>{t}</h1><p>{s}</p><script>const h=document.getElementById('h');let z=72;while(h.offsetHeight>90&&z>40)h.style.fontSize=(z-=2)+'px'</script>"""
def full(kind):
    cards=''.join(f'<img src="/img/{c}.webp" style="--r:{r}deg;--x:{x}px;animation-delay:{.15+i*.12}s">' for i,(c,r,x) in enumerate((('ks',-18,-122),('qh',-6,-42),('jd',6,42),('kc',18,122))))
    body=f'<div class=t>108 (101)<br>Card club</div><div class=s>{C["hi"]}</div>' if kind=='intro' else f'<div class=t style="font-size:50px">108 (101) Card club</div><div class=b>{C["go"]}</div><div class=s style="font-size:21px">{C["gs"]}</div><div class=ar>↓</div>'
    return f"""<!doctype html><meta charset=utf8><base href="http://localhost:8791/"><style>{mock.CSS}*{{margin:0;box-sizing:border-box}}body{{width:540px;height:960px;overflow:hidden;{BG};color:#f6eedd;font-family:Onest,'Noto Color Emoji';text-align:center}}.c{{position:absolute;top:{215 if kind=='intro' else 150}px;left:50%;width:0;height:0}}.c img{{position:absolute;width:150px;left:-75px;top:0;border-radius:12px;box-shadow:0 10px 26px #0007;transform:translateX(var(--x)) rotate(var(--r)) translateY(calc(max(var(--r),-1*var(--r))*1.2/1deg*1px));transform:translateX(var(--x)) rotate(var(--r));animation:c .6s cubic-bezier(.2,.9,.3,1.2) both}}@keyframes c{{from{{transform:translate(0,240px) rotate(0);opacity:0}}}}.t{{position:absolute;top:{500 if kind=='intro' else 440}px;width:100%;font:74px/1.08 'Yeseva One';color:#f0b93a;animation:u .6s .55s both}}.s{{position:absolute;top:{690 if kind=='intro' else 650}px;width:100%;font-size:28px;font-weight:550;animation:u .6s .8s both}}@keyframes u{{from{{opacity:0;transform:translateY(26px)}}}}.b{{position:absolute;top:545px;left:120px;width:300px;border-radius:20px;background:#b8202e;padding:20px;font-size:29px;font-weight:700;color:#fff;animation:u .5s .8s both,pp 1s 1.4s infinite alternate}}@keyframes pp{{to{{transform:scale(1.06)}}}}.ar{{position:absolute;top:700px;width:100%;font-size:52px;color:#f0b93a;animation:ar .6s infinite alternate ease-in-out}}@keyframes ar{{to{{transform:translateY(22px)}}}}.ft{{position:absolute;bottom:44px;left:44px;right:44px;font-size:17px;line-height:1.4;color:#cfe0da}}</style><div class=c>{cards}</div>{body}<div class=ft>{C['ft']}</div>"""
SC=['intro','chat','enter','inst','play','friends','call','fun','voice','more','outro']
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); q=b.new_page(viewport={'width':1080,'height':1920})
    for s in SC[1:-1]: q.set_content(frame(*C[s])); q.wait_for_timeout(120); q.evaluate('document.fonts.ready'); q.screenshot(path=f'c/{l}_{s}_f.png',omit_background=True)
    b.close(); b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--force-device-scale-factor=2'])
    for s in ('intro','outro'):
        if ONLY and s not in ONLY: continue
        q=b.new_context(viewport={'width':540,'height':960}, no_viewport=False).new_page(); q.goto(U+'privacy'); q.set_content(full(s)); q.evaluate('document.fonts.ready'); q.wait_for_timeout(300)
        q.evaluate("document.getAnimations().forEach(a=>{a.pause();a.currentTime=0})"); R=Rec(q); R.start(); q.evaluate("document.getAnimations().forEach(a=>a.play())"); R.stop(f'c/{l}_{s}',d[s]+P+(1.0 if s=='outro' else .2))
    b.close()
ENC=['-c:v','libx264','-crf','21','-preset','medium','-pix_fmt','yuv420p','-r','30','-video_track_timescale','30000']
dur=[]
for s in SC:
    if ONLY and s not in ONLY: dur.append(float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f'c/{l}_{s}_o.mp4']))); continue
    if s in('intro','outro'): cmd=['-i',f'c/{l}_{s}.mp4','-vf','scale=1080:1920:flags=lanczos']
    else: cmd=['-i',f'c/{l}_{s}.mp4','-i',f'c/{l}_{s}_f.png','-filter_complex','[0]scale=700:1476:flags=lanczos,pad=1080:1920:190:318[a];[a][1]overlay=eof_action=repeat,format=yuv420p']
    subprocess.run(['ffmpeg','-v','error','-y',*cmd,*ENC,f'c/{l}_{s}_o.t.mp4'],check=True); os.replace(f'c/{l}_{s}_o.t.mp4',f'c/{l}_{s}_o.mp4')
    dur.append(float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f'c/{l}_{s}_o.mp4'])))
open(f'c/{l}.txt','w').write(''.join(f"file '{l}_{s}_o.mp4'\n" for s in SC))
# ovoz
SR=48000; N=int(sum(dur)*SR)+SR; mix=np.zeros(N,np.float32)
def put(k,t,g=1):
    w=wave.open(f'v/{l}_{k}.wav'); a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768; i=int(t*SR); mix[i:i+len(a)]+=a*g
t=0
for s,x in zip(SC,dur):
    if s=='voice': t1=d['v1']+.25; put('v1',t+.1); put('say',t+t1,1.1); put('v2',t+t1+d['say']+1.15)
    else: put(s,t+.12)
    t+=x
bed=np.zeros(N,np.float32); ch=[[57,60,64,69],[53,57,60,65],[48,55,60,64],[55,59,62,67]]; k=0; T0=0.0
while T0<t-1.6:
    c=ch[(k//8)%4]; f=440*2**((c[[0,2,1,3,2,1,3,2][k%8]]+12-69)/12); n=int(1.5*SR); z=np.arange(n)/SR; y=(np.sin(2*np.pi*f*z)+.35*np.sin(4*np.pi*f*z)*np.exp(-6*z))*np.exp(-3.2*z)*np.minimum(1,z*200); i=int(T0*SR); m=min(n,N-i); bed[i:i+m]+=y[:m]*.022; T0+=.34; k+=1
mix=np.tanh((mix+bed)[:int(t*SR)]); w=wave.open(f'c/{l}.wav','w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((np.clip(mix,-1,1)*32000).astype(np.int16).tobytes()); w.close()
os.makedirs('out',exist_ok=True)
subprocess.run(['ffmpeg','-v','error','-y','-f','concat','-i',f'c/{l}.txt','-i',f'c/{l}.wav','-map','0:v','-map','1:a','-c:v','copy','-c:a','aac','-b:a','112k','-movflags','+faststart',f'out/{l}.mp4'],check=True)
subprocess.run(['ffmpeg','-v','error','-y','-ss','2.6','-i',f'out/{l}.mp4','-frames:v','1','-vf','scale=180:320',f'out/{l}.jpg'],check=True)
print(l,round(t,1),'s',os.path.getsize(f'out/{l}.mp4')/1e6,'MB')
