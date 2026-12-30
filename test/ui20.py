# 2.0: bosh sahifa, qoida, darajali bot, hisobot, tahlil, jonli, uzoq oʻyin, hisoblar, yutuqlar (8787)
import sys,json
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
LEG="(()=>{const g=TABLE.V.v;if(g.phase!=='play'||g.turn!==TABLE.V.me)return null;const q=TABLE.pg(),c=g.hand.find(x=>q.legal(x));return c===undefined?-1:c})()"
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome')
    A=mk(b,'Murodjon',105,'m'); B=mk(b,'Lola',107,'f'); Z=mk(b,'Tomosha',110,'m'); sh=lambda q,n:q.screenshot(path=O+n+'.png')
    def play(q,lim=150):
        t=time.time()
        while time.time()-t<lim and q.evaluate("TABLE.V?.st")!='done': bot(q); q.wait_for_timeout(110)
        return q.evaluate("TABLE.V?.st")=='done'
    A.wait_for_timeout(900); sh(A,'m_home'); ok(A.locator('.q3 button').count()==3,'fan yonida uch joy'); ok('LIVE' in (A.text_content('.tiles button:nth-child(1)') or '') and A.evaluate("document.querySelector('.tiles button').dataset.go==='live'"),'birinchi boʻlim LIVE')
    # qoida
    A.evaluate("APP.quick()"); A.wait_for_selector('.pap'); A.click('[data-do=qs][data-v="0"]'); A.wait_for_selector('.lvl'); A.wait_for_timeout(300); sh(A,'m_quick'); ok(A.locator('.lvl button').count()==21,'21 daraja bot'); A.locator('.pap').screenshot(path=O+'m_lv.png')
    A.click('[data-do=rl20]'); A.wait_for_selector('.rlf'); sh(A,'m_rl'); A.select_option('.rle[data-i="6"] [data-f=k]','0'); A.wait_for_timeout(100); A.select_option('.rle[data-i="1"] [data-f=n]','3'); A.click('[data-rg=qb]'); A.click('#dlg [data-ok]'); A.wait_for_timeout(300); ok('3' in A.inner_text('.rlq b'),'3 ta oʻzgarish',A.inner_text('.rlq'))
    A.click('[data-do=ql][data-v="120"]'); A.wait_for_timeout(200); A.click('[data-do=qb]'); A.wait_for_selector('#hd .card',timeout=9000); A.wait_for_timeout(700); sh(A,'m_tab'); ok('bl' in A.get_attribute('#rlb','class'),'Qoida tugmasi yonib turadi'); ok('Mergan' in A.inner_text('#ops'),'bot nomi')
    A.click('#rlb'); A.wait_for_selector('.rld'); sh(A,'m_rule'); ok(A.locator('.rld>div').count()==3,'uchta farq koʻrinadi'); A.click('#dlg .btn.go'); A.click('[data-t=chat]'); A.wait_for_selector('#ti'); A.fill('#ti','Salom, botmisiz?'); A.keyboard.press('Enter'); A.wait_for_timeout(5200); sh(A,'m_chat'); ok(A.locator('#tc p').count()>=2,'bot javob yozdi',A.inner_text('#tc')); A.click('#dlg [data-x]')
    q=play(A,420); sh(A,'zz'); ok(q,'oʻyin tugadi',A.evaluate("JSON.stringify([TABLE.V?.st,TABLE.V?.v,TABLE.V?.left])")); A.wait_for_selector('#anr [data-a=an]',timeout=20000); A.wait_for_timeout(500); sh(A,'m_end'); A.click('#anr [data-a=an]'); A.wait_for_selector('.anp'); sh(A,'m_rep'); A.click('#dlg [data-f]'); A.wait_for_selector('.anl',timeout=30000); A.wait_for_timeout(200); sh(A,'m_deep'); A.click('#dlg [data-l="1"]'); A.wait_for_timeout(200); sh(A,'m_deep2'); ok(A.locator('.anl>div').count()>0,'hamma yurish baholangan'); A.click('#dlg [data-x]'); A.click('#dlg [data-x]'); A.wait_for_selector('#anr'); A.click('#dlg [data-a=home]'); A.wait_for_timeout(300)
    A.evaluate("APP.go('an')"); A.wait_for_selector('.anr0'); sh(A,'m_an'); A.click('.anr0'); A.wait_for_selector('.anp'); ok(True,'oxirgi oʻyindan tahlil ochildi'); A.click('#dlg [data-x]'); A.evaluate("APP.go('st20')"); A.wait_for_selector('.kv'); sh(A,'m_st'); A.evaluate("APP.go('ach')"); A.wait_for_selector('.ac'); sh(A,'m_ach'); ok('/1000' in A.inner_text('.big'),'1000 yutuq')
    # mashq (internetsiz) ham
    A.evaluate("TABLE.start({n:3,deal:5,packs:1,mode:'single',stake:0,lv:60,team:0})"); A.wait_for_selector('#hd .card'); ok(play(A,200),'mashq tugadi',A.evaluate("TABLE.V?.v?.phase")); 
    if A.evaluate("!!document.querySelector('[data-a=watch]')"): A.click('[data-a=watch]')
    A.wait_for_selector('#anr [data-a=an]',timeout=40000); sh(A,'m_loc'); A.evaluate("TABLE.back()"); A.wait_for_timeout(300); ok(A.evaluate("STORE.get('an20'+NET.me.id,[]).length")==1,'mashq ham saqlandi')
    # jonli
    rid=A.evaluate("NET.do('mk',{n:2,deal:5,packs:1,mode:'single',stake:0,open:1,rl:{c:[[0,0]]}}).then(r=>r.id)"); A.evaluate(f"TABLE.enter('{rid}')"); B.evaluate(f"TABLE.enter('{rid}')"); B.wait_for_selector('#dlg [data-y]',timeout=8000); sh(B,'m_warn'); ok('oʻzgartirilgan' in B.inner_text('#dlg'),'qoida oʻzgargani haqida ogohlantirish'); B.click('#dlg [data-y]'); A.click('[data-l=go]'); B.click('#rdb'); A.wait_for_selector('#hd .card',timeout=8000)
    Z.wait_for_timeout(8500); sh(Z,'m_home2'); ok(Z.locator('.lvd.on').count()==1,'LIVE yonib turadi'); Z.click('[data-go=live]'); Z.wait_for_selector('.lrw'); sh(Z,'m_live'); Z.click('.lrw'); Z.wait_for_selector('#hd .bck',timeout=8000); Z.wait_for_timeout(600); sh(Z,'m_eye'); ok(Z.evaluate("TABLE.V.wt===1&&TABLE.V.v.hand.length===0"),'tomoshabin kartani koʻrmaydi')
    for k in range(400):
        if A.evaluate("TABLE.V?.st")=='done': break
        bot(A); bot(B); A.wait_for_timeout(60)
    Z.wait_for_selector('#anr [data-a=an]',timeout=20000); Z.wait_for_timeout(400); sh(Z,'m_eye2'); 
    for q in (A,B,Z): q.evaluate("TABLE.back();APP.dlg();APP.go('home')")
    Z.evaluate("APP.go('live')"); Z.wait_for_timeout(600); ok(Z.locator('#lvo .anr0').count()==1,'tugagan jonli oʻyin roʻyxatda',Z.locator('#lvo .anr0').count()); sh(Z,'m_live2')
    A.evaluate("APP.go('leader')"); A.wait_for_timeout(500); A.click('[data-g=tb] [data-v=acc]'); A.wait_for_timeout(500); sh(A,'m_top'); A.evaluate("APP.go('free')"); A.wait_for_timeout(500); sh(A,'m_free'); ok(A.locator('[data-frq]').count()==2,'boʻsh oʻyinchilar')
    # uzoq oʻyin
    A.evaluate("APP.quick()"); A.wait_for_selector('[data-do=mk]'); A.click('[data-do=mk]'); A.wait_for_selector('[data-do=lo20]'); A.click('[data-do=lo20][data-v="7"]'); A.wait_for_timeout(200); sh(A,'m_mk'); A.click('#dlg [data-ok]'); A.wait_for_function("TABLE.V?.st==='lobby'"); A.wait_for_timeout(300); sh(A,'m_lob'); rid=A.evaluate("TABLE.V.id"); B.evaluate(f"TABLE.enter('{rid}')"); B.wait_for_function("TABLE.V?.st==='lobby'"); A.wait_for_timeout(300); A.click('[data-l=go]'); A.wait_for_selector('#hd .card',timeout=8000); A.wait_for_timeout(500); sh(A,'m_long'); ok('kun' in A.inner_text('#ms'),'uzoq oʻyin muddati',A.inner_text('#ms')); A.evaluate("TABLE.back()"); A.wait_for_timeout(900); ok(A.locator('.lg1').count()==1,'uzoq oʻyin bosh sahifada'); sh(A,'m_home3')
    A.evaluate("APP.go('settings')"); A.wait_for_timeout(400); A.evaluate("document.querySelector('.acs')?.scrollIntoView({block:'center'})"); A.wait_for_timeout(200); sh(A,'m_set'); ok(A.locator('.acs').count()==1,'hisoblar boʻlimi'); A.evaluate("document.querySelector('#view').scrollTop=1e6"); A.wait_for_timeout(200); sh(A,'m_set2')
    A.evaluate("APP.go('mktour')"); A.wait_for_selector('.pap'); A.wait_for_timeout(200); A.screenshot(path=O+'m_tour.png'); 
    # doʻst onlayn boʻldi
    A.evaluate("TABLE.start({n:2,deal:5,packs:1,mode:'single',stake:0,lv:0,team:0})"); A.wait_for_selector('#hd .card'); A.evaluate("NET.fire('on',{id:'5',on:true,nick:'Doʻstim'})"); A.wait_for_timeout(500); ok(A.locator('.fon').count()==1,'doʻst onlayn boʻlgani bildirildi'); sh(A,'m_fon')
    b.close()
print('JS xato:',js if 'js' in globals() else ''); print('XATO:',er)
