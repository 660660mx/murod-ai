import os,sys,time,json,base64,subprocess,glob
src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'ui25.py')).read(); exec(src[:src.index('# 2.2: yangi bosh')])
# 2.4: telefonda eshitish va tabiiy ovoz. Modellar shu kompyuterdan beriladi (MODEL papkasi: asr/*.gz, edge/*)
M=os.environ.get('MODEL','/home/claude/v24/out')
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required'])
    cx0=[]; 
    def rt(r):
        u=r.request.url; f=u.split('/')[-1] if 'TinyASR' in u or 'tinyasr' in u else u.split('/edge/')[-1]; q=(M+'/asr/' if 'inyA' in u or 'tinyasr' in u else M+'/edge/')+f; cx0.append(f); r.fulfill(body=open(q,'rb').read(),headers={'access-control-allow-origin':'*','content-length':str(os.path.getsize(q))})
    A=mk(b,'Ovoz27',105,'m'); A.context.route('https://huggingface.co/**',rt); A.set_viewport_size({'width':360,'height':721}); ev=A.evaluate; W=A.wait_for_timeout; sh=lambda n:A.screenshot(path=O+n+'.png')
    assert ev("UZAI.kerakmi()&&!UZAI.bor()&&!UZAI.ovozBor()"); ev("UZAI.oyna()"); W(400); sh('27oyna'); A.click('#dlg [data-k="2"]'); A.wait_for_function("UZAI.bor()&&UZAI.ovozBor()&&UZAI.st.p==null",timeout=120000); print('✓ ikkala model yuklandi, fayllar:',len(cx0),'tezlik (1 s ovozga):',round(ev("UZAI.st.pace"),2))
    pc=lambda f:base64.b64encode(subprocess.run(['ffmpeg','-v','error','-i',f,'-ar','16000','-ac','1','-f','s16le','-'],capture_output=True).stdout).decode()
    ev("()=>{window.dk=b=>Float32Array.from(new Int16Array(Uint8Array.from(atob(b),c=>c.charCodeAt(0)).buffer),v=>v/32768)}")
    q=sorted(glob.glob('/tmp/q/*.wav'))
    if q: r=[ev("async b=>UZAI.eshit(dk(b))",pc(f)) for f in q]; print('✓ eshitdi:',r); assert 'botimni qanday ochaman' in r[0],r[0]
    # gapiradi: ovoz yozib olinib, oʻzining tanigichi bilan tekshiriladi
    r=ev("""async()=>{const c=new AudioContext();const L=[];const o=c.createBufferSource.bind(c);c.createBufferSource=()=>{const s=o();const st=s.start.bind(s);s.start=t=>{L.push([t,s.buffer.getChannelData(0)]);st(t)};return s};let b=0;const t0=performance.now();const ok=await UZAI.gapir('Sizda 240 ta odam bor. Keling, turnir ochib koʻramiz!',{c,boshlandi:()=>{b=performance.now()-t0}});let g=0;for(let i=1;i<L.length;i++)g=Math.max(g,L[i][0]-(L[i-1][0]+L[i-1][1].length/24000));const n=L.reduce((a,x)=>a+x[1].length,0),y=new Float32Array(n);let p=0;for(const x of L){y.set(x[1],p);p+=x[1].length}const z=new Float32Array(Math.floor(n/1.5));for(let i=0;i<z.length;i++)z[i]=y[Math.floor(i*1.5)];return [ok,Math.round(b),g,n/24000,await UZAI.eshit(z)]}"""); print('✓ gapirdi: boshlanishi',r[1],'ms, eng katta uzilish',round(r[2],3),'s, uzunligi',round(r[3],1),'s, matni:',r[4]); assert r[0] and 'turnir' in r[4].lower()
    ev("APP.go('home')"); ev("void H23.open('adm')"); A.wait_for_function("H23.bc?.b?.ofis&&H23.bc.mic&&!H23.bc.talk",timeout=90000); assert ev("EAR23.m")=='oz'; assert not ev("!!document.querySelector('.bcs [data-k=ai]')"); print('✓ suhbatda oʻz tanigichi ishlaydi:',ev("EAR23.m"))
    if q:
        ev("b=>{window.HX=[];const h=EAR23.cb;EAR23.cb=x=>{HX.push(x);h(x)};EAR23.srv(dk(b))}",pc(q[0])); A.wait_for_function("HX.length&&H23.bc.vt",timeout=20000); print('✓ savol ovozdan darsga oʻtdi:',ev("HX[0]")); W(2500); sh('27dars')
    ev("H23.bc.e.querySelector('[data-b=end]').click()"); W(800)
    # internetsiz qayta ochilganda ham modellar bor
    n=len(cx0); A.reload(); A.wait_for_function('NET.ok',timeout=20000); assert ev("UZAI.bor()&&UZAI.ovozBor()"); assert ev("(async()=>await UZAI.quloq('uz')&&await UZAI.ovoz())()"); assert len(cx0)==n,'qayta yuklandi'; print('✓ qayta ochilganda modellar xotiradan olindi')
    print('xato:',[e for e in er if 'GL Driver' not in e][:5]); assert not [e for e in er if 'GL Driver' not in e and 'Failed to load' not in e and 'sandbox' not in e]; print('HAMMASI OʻTDI')
