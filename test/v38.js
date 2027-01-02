/* Admin ilovasi botda faqat egasiga. Soxta Telegram (8791) bilan; sinov nusxasida m.json ga kichik «adm» fayl qoʻyiladi */
const F=require('fs').readFileSync(__dirname+'/tg.js','utf8').split('\n');eval(F.slice(0,7).join('\n').replace(/\bconst /g,'var ').replace('/* Telegram','/* T').replace(/let n=0;/,'var n=0;').replace(/let n0=0;/,'var n0=0;'));
(async()=>{await fetch(U+'/js/config.js');await sleep(1500);const ali=usr(101,'Ali'),val=usr(202,'Vali');const k=(await post('/api/admin',{m:'login',login:'egasi',pass:'sinov-parol-108'})).token,AD=(m,o={})=>post('/api/admin',{m,...o},k),L=async(ms=500)=>{await sleep(ms);return log()};
 for(const u of[ali,val]){await hook(msg(u,'/start'));await hook({callback_query:{id:'1',from:u,data:'g:uz',message:{message_id:5,chat:{id:u.id}}}})}for(let i=0;i<4;i++)await L(1500);   // botni birinchi ochganda oʻyin APK oʻzi boradi, u hisobga olinmaydi
 const doc=l=>l.filter(x=>x.m==='sendDocument');
 const r=await AD('tg');A(r.adm,'m.json da adm yoʻq');A((await post('/api/admin',{m:'tgadm'})).err);
 await hook(msg(val,'/adminka'));let l=await L(700);A.equal(doc(l).length,0);ok('begona odam admin ilovasini ololmaydi');
 const g=await AD('tgadm'),c=new URL(g.u).searchParams.get('start');await hook(msg(ali,'/start '+c));l=await L(1200);A.equal(doc(l).length,1,JSON.stringify(l).slice(0,400));A(JSON.stringify(doc(l)[0]).includes('101'));ok('panel havolasi bilan egasiga admin APK keldi');
 await hook(msg(val,'/start '+c));l=await L(700);A.equal(doc(l).length,0);ok('havola ikkinchi marta ishlamaydi');
 await hook(msg(ali,'/adminka'));l=await L(900);A.equal(doc(l).length,1);ok('/adminka egasida ishlaydi');
 await AD('tgadm',{off:1});await hook(msg(ali,'/adminka'));l=await L(700);A.equal(doc(l).length,0);ok('huquq qaytarib olinadi');
 await hook(msg(val,'/ilova'));l=[];for(let i=0;i<20&&!doc(l).length;i++)l=await L(1000);A.equal(doc(l).length,1);ok('oʻyin APK hammaga boradi');console.log(n+' ta tekshiruv oʻtdi');process.exit(0)})().catch(e=>{console.error('XATO',e);process.exit(1)});
