# 1.7: yonma-yon oʻyinda QR kod, ulanish usuli (soxta plagin, soxta kamera)
import subprocess
src=open('/home/claude/go108/test/near.py').read(); exec(src.split('\nwith sync_playwright')[0])
with sync_playwright() as p:
    kod=''
    def ochish(b,names):
        cx=b.new_context(viewport={'width':412,'height':869},device_scale_factor=2,has_touch=True,is_mobile=True); L=[]
        for i,n in enumerate(names):
            q=cx.new_page(); q.on('pageerror',lambda m:er.append(str(m)[:300])); q.add_init_script(f"const G=Storage.prototype.getItem,P=Storage.prototype.setItem;Storage.prototype.getItem=function(k){{return G.call(this,'{i}'+k)}};Storage.prototype.setItem=function(k,v){{return P.call(this,'{i}'+k,v)}};if(!localStorage.getItem('go108.me'))localStorage.setItem('go108.me',JSON.stringify({{ok:true,nick:'{n}',av:{[105,107][i]},adult:true,bit:10000,skill:.4}}))"); q.goto('http://localhost:8787/'); q.wait_for_function("self.NEAR&&APP.page==='home'"); q.evaluate("NET.off();NET.start=async()=>false"); q.evaluate(MOCK,'e%d'%i); q.evaluate("NET.ok=false"); L.append(q)
        return L
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A,B=ochish(b,('Murodjon','Lola'))
    A.evaluate("APP.go('near')"); A.wait_for_selector('[data-nr=h]'); A.wait_for_timeout(300); A.screenshot(path=O+'q_page.png'); A.click('[data-nr="how:w"]'); A.wait_for_timeout(200); ok('hotspot' in A.inner_text('.pg'),'usul izohi almashadi'); A.click('[data-nr="how:a"]'); A.wait_for_timeout(200); A.click('[data-nr=h]'); A.wait_for_selector('#qrb svg'); A.wait_for_timeout(300); A.screenshot(path=O+'q_lob.png')
    A.locator('#qrb svg').screenshot(path='/tmp/qr.png'); url=A.evaluate("NEAR.link()"); print(len(url),url[:70])
    B.evaluate("u=>NEAR.take(u)",url); B.wait_for_selector('.lb1',timeout=8000); A.wait_for_function("TABLE.V.seats.length===2"); ok(True,'kod oʻqilgach darrov stolga kirdi'); ok(not B.query_selector('#qrb'),'mehmonda kod koʻrinmaydi')
    B.evaluate("TABLE.D.quit()"); B.wait_for_timeout(700); ok(B.evaluate("NEAR.take('https://example.com/n/abc')")==False,'begona kod qabul qilinmaydi'); B.evaluate("NEAR.joinQR('buzuq')"); B.wait_for_timeout(200); ok(B.evaluate("t('qrBad')") in B.inner_text('#tst'),'buzuq kod: tushunarli xabar'); b.close()
    # soxta kamera: koddan video
    subprocess.run('convert /tmp/qr.png -resize 420x420 -gravity center -background "#886" -extent 720x1280 /tmp/qrf.png && ffmpeg -y -loglevel error -loop 1 -i /tmp/qrf.png -t 1 -r 10 -pix_fmt yuvj420p /tmp/qr.mjpeg',shell=True,check=True)
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--use-file-for-fake-video-capture=/tmp/qr.mjpeg']); Z=ochish(b,('Zed',))[0]; Z.evaluate("NEAR.joinQR=0;self.G0=null"); Z.evaluate("APP.go('near')"); Z.wait_for_selector('[data-nr=q]'); Z.click('[data-nr=q]'); Z.wait_for_selector('#dlg [data-y]'); Z.click('#dlg [data-y]'); Z.wait_for_selector('#qrw',timeout=8000); Z.wait_for_timeout(250); Z.screenshot(path=O+'q_cam.png'); Z.wait_for_function("NEAR.role==='guest'",timeout=15000); Z.wait_for_timeout(400); Z.screenshot(path=O+'q_go.png'); ok('Murodjon' in Z.inner_text('#nrl'),'kamera kodni oʻqidi va stolni qidira boshladi'); b.close()
print('XATO:',er)
