# 1.6: yonma-yon oʻyin. Telefonlar oʻrniga bitta brauzerdagi 3 ta oyna, plagin oʻrniga BroadcastChannel
import sys,json
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
MOCK="""id=>{const c=new BroadcastChannel('bt');let f=()=>{},name='',role='';const L=new Set();c.onmessage=({data:d})=>{if(d.k==='adv'&&role==='find')f({t:'see',id:d.f,n:d.n});if(d.k==='seek'&&role==='host')c.postMessage({k:'adv',f:id,n:name});if(d.to!==id)return;if(d.k==='req'){L.add(d.f);f({t:'ask',id:d.f,n:d.n});f({t:'in',id:d.f});c.postMessage({k:'acc',f:id,to:d.f})}if(d.k==='acc'){L.add(d.f);f({t:'in',id:d.f})}if(d.k==='msg')f({t:'msg',id:d.f,x:d.x});if(d.k==='bye'){L.delete(d.f);f({t:'out',id:d.f})}};
NEAR.mock={addListener:async(e,h)=>{f=h;return{}},allow:async()=>({ok:true}),host:async o=>{role='host';name=o.n;c.postMessage({k:'adv',f:id,n:name})},find:async o=>{role='find';name=o.n;c.postMessage({k:'seek',f:id})},join:async o=>c.postMessage({k:'req',f:id,to:o.id,n:name}),send:async o=>{for(const t of o.ids)c.postMessage({k:'msg',f:id,to:t,x:o.x})},drop:async o=>{c.postMessage({k:'bye',f:id,to:o.id});L.delete(o.id)},quiet:async()=>{},stop:async()=>{for(const t of L)c.postMessage({k:'bye',f:id,to:t});L.clear();role=''}};window.CUT=()=>{for(const t of [...L]){c.postMessage({k:'bye',f:id,to:t});L.delete(t);f({t:'out',id:t})}}}"""
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=2,has_touch=True,is_mobile=True); Q=[]
    for i,n in enumerate(('Murodjon','Lola','Anvar')):
        q=cx.new_page(); q.on('pageerror',lambda m:print(' JS',str(m)[:300])); q.add_init_script(f"const G=Storage.prototype.getItem,P=Storage.prototype.setItem;Storage.prototype.getItem=function(k){{return G.call(this,'{i}'+k)}};Storage.prototype.setItem=function(k,v){{return P.call(this,'{i}'+k,v)}};if(!localStorage.getItem('go108.me'))localStorage.setItem('go108.me',JSON.stringify({{ok:true,nick:'{n}',av:{[105,107,110][i]},adult:true,bit:10000,skill:.4}}));localStorage.setItem('go108.gd20','1');localStorage.setItem('go108.eyeok','1');localStorage.setItem('go108.shr1','1')"); q.goto('http://localhost:8787/'); q.wait_for_function("self.NEAR&&APP.page==='home'"); q.evaluate("NET.off();NET.start=async()=>false"); q.evaluate(MOCK,'e%d'%i); Q.append(q)
    A,B,C=Q; sh=lambda q,n:q.screenshot(path=O+n+'.png'); A.wait_for_timeout(500)
    for q in Q: q.evaluate("NET.ok=false")
    A.evaluate("APP.go('near')"); A.wait_for_selector('[data-nr=h]'); sh(A,'n_page'); A.click('[data-nr="n:4"]'); A.wait_for_timeout(200); A.click('[data-nr=h]'); A.wait_for_selector('.lb1'); ok('Murodjon' in A.inner_text('.lb1'),'stol internetsiz ochildi')
    for q in (B,C): q.evaluate("APP.go('near')"); q.wait_for_selector('[data-nr=f]'); q.click('[data-nr=f]'); q.wait_for_selector('#nrl [data-nr^="j:"]'); 
    sh(B,'n_find'); 
    for q in (B,C): q.click('#nrl [data-nr^="j:"]'); q.wait_for_selector('.lb1')
    A.wait_for_function("TABLE.V.seats.length===3"); A.wait_for_timeout(300); sh(A,'n_lob'); sh(B,'n_lob2'); ok(B.evaluate("!document.querySelector('[data-l=go]')") and A.evaluate("!!document.querySelector('[data-l=go]')"),'faqat stol egasi boshlaydi')
    A.click('[data-l=bot]'); A.wait_for_function("TABLE.V.seats.length===4"); A.click('[data-l=go]')
    for q in Q: q.wait_for_selector('#hd')
    A.wait_for_timeout(400); sh(B,'n_game'); ok(B.evaluate("TABLE.V.v.p.length===4&&!('hand' in TABLE.V.v.p[0])"),'boshqa odam kartasi yuborilmaydi'); ok(len({q.evaluate("JSON.stringify(TABLE.V.v.pile)") for q in Q})==1,'hammada bir xil stol')
    A.screenshot(path=O+'nchat.png'); A.click('[data-t=chat]') ; A.fill('#ti','Salom!'); A.press('#ti','Enter'); B.wait_for_selector('.bub'); ok('Salom' in B.inner_text('.bub'),'chat keldi'); A.evaluate("APP.dlg()")
    # uzilish va qaytish
    C.evaluate("CUT()"); C.wait_for_timeout(1500); ok(C.evaluate("TABLE.open"),'uzilganda stol yopilmaydi'); A.wait_for_timeout(800); ok(A.evaluate("TABLE.V.seats.find(x=>x.name==='Anvar').on"),'oʻzi qayta ulandi')
    t=time.time()
    while time.time()-t<200 and A.evaluate("TABLE.V?.st")!='done':
        for q in Q: bot(q)
        A.wait_for_timeout(100)
    ok(all(q.evaluate("TABLE.V.st")=='done' for q in Q),'oʻyin uchala telefonda tugadi'); A.wait_for_timeout(1200); sh(B,'n_end'); 
    for q in Q: q.click('[data-a=more]')
    A.wait_for_function("TABLE.V.st==='play'",timeout=8000); ok(True,'yana oʻynash'); A.evaluate("TABLE.D.quit()"); B.wait_for_function("!TABLE.open",timeout=8000); ok(True,'egasi chiqsa stol yopiladi'); print('XATO:',er)
