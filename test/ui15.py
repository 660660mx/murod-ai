# 1.5: sheriklik ekranlari (8787)
import sys,json
src=open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]; exec(src)
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else '',flush=True)
    if not c: er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Murodjon',105,'m'); B=mk(b,'Lola',107,'f'); sh=lambda q,n:q.screenshot(path=O+n+'.png')
    A.evaluate("APP.go('quick')"); A.wait_for_timeout(600); A.click('[data-do=qk][data-v="1"]'); A.wait_for_timeout(300); A.click('[data-do=qz][data-v="3"]'); A.wait_for_timeout(300); sh(A,'g_quick')
    A.evaluate("APP.go('mktour')"); A.wait_for_timeout(500); A.click('[data-do=tkd][data-v="1"]'); A.wait_for_timeout(300); A.click('[data-do=ttn][data-v="4"]'); A.wait_for_timeout(300); sh(A,'g_mkt'); ok('8' in A.inner_text('.pap'),'4 jamoa × 2'); A.click('[data-do=tmk]'); A.wait_for_selector('.tms'); tid=A.evaluate("APP.page.slice(5)")
    B.evaluate(f"APP.go('tour-{tid}')"); B.wait_for_selector('.tms'); B.click('[data-do=ttm][data-k="0"]'); B.wait_for_timeout(700); sh(B,'g_team'); ok(B.evaluate("document.querySelector('.tmb.my b').textContent").endswith('1'),'Lola 1-jamoaga kirdi'); B.click('[data-do=ttm][data-k="2"]'); B.wait_for_timeout(700); ok(B.evaluate("document.querySelector('.tmb.my b').textContent").endswith('3'),'3-jamoaga oʻtdi')
    A.evaluate("Object.assign(STORE.last,{on:0});APP.go('quick')"); A.wait_for_timeout(500); A.click('[data-do=qz][data-v="2"]'); A.wait_for_timeout(200); A.click('[data-do=qm][data-v="108"]'); A.wait_for_timeout(200); A.click('[data-do=qb]'); A.wait_for_selector('#hd'); A.wait_for_timeout(900); sh(A,'g_tab'); ok(A.evaluate("TABLE.V.v.o.teams===2&&TABLE.V.seats.length===4&&!!document.querySelector('.tsc')"),'2x2 stol, jamoa hisobi')
    A.evaluate("window.IDLE_MS=1500"); A.wait_for_timeout(3500); ok(not A.evaluate("IDLE.on"),'stolda gapirmaydi')
    B.evaluate("APP.dlg();APP.go('home')"); B.bring_to_front(); B.mouse.click(5,5); B.evaluate("window.IDLE_MS=1500"); B.wait_for_timeout(4200); ok(B.evaluate("IDLE.on&&!!IDLE.au&&!IDLE.au.paused"),'kutib qolsa ovozli taklif'); sh(B,'g_idle'); B.mouse.click(200,300); B.wait_for_timeout(300); ok(not B.evaluate("IDLE.on||IDLE.au"),'tegilsa jim boʻladi'); B.evaluate("STORE.set.idle=false"); B.wait_for_timeout(4000); ok(not B.evaluate("IDLE.on"),'sozlamadan oʻchadi')
    for q in (A,B): ok(q.evaluate("document.documentElement.scrollWidth")<=413,'eni')
    b.close()
print('XATO',er)
