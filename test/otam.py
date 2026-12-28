# 1.7: APK dagi yangilanish tartibi (soxta plagin): yuklash, keyingi ochilishga qoʻyish, darrov yangilash, buzuq versiya
exec(open('/home/claude/go108/test/ui.py').read().split("with sync_playwright() as p:")[0]); er=[]
def ok(c,s,x=''):
    print(('✓ ' if c else '✗ ')+s,x if not c else ''); c or er.append(s)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome'); A=mk(b,'Anvar',105,'m'); A.on('pageerror',lambda e:er.append(str(e)))
    A.evaluate("""()=>{self.LOG=[];self.BL=[];const f=n=>async o=>{LOG.push([n,o]);if(n==='list')return{bundles:BL};if(n==='current')return{bundle:{id:'builtin'}};if(n==='download'){const x={id:'b1',version:o.version,status:'pending'};BL.push(x);return x}return{}};OTA.mock=new Proxy({},{get:(_,k)=>f(k)});GO108.v='eski00000000';GO108.build=120;STORE.put('otaB','eski00000000')}""")
    A.evaluate("OTA.check()"); A.wait_for_timeout(2500); L=A.evaluate("LOG.map(x=>x[0])"); d=A.evaluate("LOG.find(x=>x[0]==='download')?.[1]"); ok(L[:3]==['list','download','next'],'yuklab, keyingi ochilishga qoʻydi',L); ok(d and len(d['manifest'])>300 and any(x['file_name']=='js/config.js' for x in d['manifest']),'fayllar roʻyxati toʻliq'); ok('Yangilanish tayyor' in A.inner_text('#dlg'),'oʻyinchidan soʻradi'); A.click('#dlg [data-y]'); A.wait_for_timeout(300); ok(A.evaluate("LOG.at(-1)[0]")=='set','bosilsa darrov yangilanadi')
    A.evaluate("LOG.length=0;BL[0].status='error';OTA.check()"); A.wait_for_timeout(800); ok(A.evaluate("LOG.map(x=>x[0])")==['list'] and A.evaluate("STORE.get('otaX')")==A.evaluate("NET.conf.ota.v"),'buzilgan versiya qayta yuklanmaydi va serverga aytiladi'); A.evaluate("LOG.length=0;OTA.check()"); A.wait_for_timeout(300); ok(A.evaluate("LOG.length")==0,'ikkinchi marta urinmaydi')
    A.evaluate("STORE.put('otaX','');STORE.put('otaB',NET.conf.ota.v);LOG.length=0;OTA.check()"); A.wait_for_timeout(500); ok(A.evaluate("LOG[0][0]+LOG[0][1].id")=='nextbuiltin','oldingi versiya APK ning oʻzida boʻlsa, yuklamaydi'); b.close()
print('XATO',er)
