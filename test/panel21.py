# 2.1 panel sahifalari (8791)
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0].replace('8787','8791')); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else ''); c or er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Anvar',105,'m')
    A.evaluate("TABLE.enter&&NET.do('mk',{lv:50,n:2,team:0,deal:5,packs:1,mode:'single',name:'x'}).then(r=>TABLE.enter(r.id))"); A.wait_for_function("TABLE.V?.st==='play'",timeout=15000)
    for k in range(1500):
        if A.evaluate("TABLE.V?.v?.phase==='over'"): break
        A.evaluate("document.querySelector(\"#dlg [data-s]\")&&document.querySelector(\"#dlg [data-s]\").click()")
        if A.evaluate("TABLE.mine()"): A.evaluate("(()=>{const g=TABLE.pg(),c=TABLE.V.v.hand.find(x=>g.legal(x));c!==undefined?TABLE.act('play',{c,s:TABLE.w(c)?1:undefined,m:1}):TABLE.act(TABLE.V.v.drew?'pass':'draw',{m:1})})()")
        A.wait_for_timeout(200)
    A.wait_for_timeout(2500)
    cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=1.3,is_mobile=True,has_touch=True); D=cx.new_page(); D.on('pageerror',lambda e:er.append('admin '+str(e)))
    def sh(n): D.wait_for_timeout(500); D.screenshot(path=O+n+'.png'); w=D.evaluate("document.documentElement.scrollWidth"); ok(w<=413,n+' enga sigʻdi',w)
    D.goto('http://localhost:8791/admin/'); D.fill('#p','sinov-parol-108'); D.click('.b.p'); D.wait_for_selector('.g .k'); D.click('[data-t=more]'); sh('p21more')
    D.evaluate("ADMX.goT('ab21')"); D.wait_for_selector('#q21'); D.fill('#q21','Anvar'); D.wait_for_selector('.r[data-a21]',timeout=6000); sh('p21ab'); D.click('.r[data-a21]'); D.wait_for_selector('details.r0'); D.click('details.r0 summary'); sh('p21u'); ok('Oxirgi 10' in D.inner_text('#v'),'oʻyinchi tahlili')
    D.evaluate("ADMX.goT('s21')"); D.wait_for_selector('[data-sv21]'); D.fill('[data-n1=rw]','7'); D.click('[data-sv21]'); D.wait_for_timeout(900); ok(D.input_value('[data-n1=rw]')=='7','sozlama saqlandi'); D.click('[data-ai21]'); D.wait_for_function("/✅|❌/.test(document.querySelector('#ai21').textContent)",timeout=20000); ok('✅' in D.inner_text('#ai21'),'AI sinovi',D.inner_text('#ai21')); sh('p21s')
    D.evaluate("ADMX.goT('ad21')"); D.wait_for_selector('[data-as21]'); D.fill('[data-k1=at]','Sinov eʼlon'); D.fill('[data-k1=ax]','Matn'); D.select_option('[data-k1=aa]','nur'); D.click('[data-as21]'); D.wait_for_selector('[data-ad21]'); sh('p21ad'); ok(True,'eʼlon joylandi')
    D.evaluate("ADMX.goT('bc21')"); D.wait_for_selector('[data-bs21]'); sh('p21bc'); b.close()
print('XATO',er)
