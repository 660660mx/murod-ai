// Shaxsiy lugʻat aniqligi: node test/vlearn.js PAPKA (soʻz_tr0.mp3 – oʻrgatish, soʻz_te0.mp3 – sinov)
process.chdir(process.argv[2]||'/tmp/vl');
const fs=require('fs'),{execFileSync:x}=require('child_process'),L=require(__dirname+'/../www/js/vlearn.js');
const pcm=(f)=>{const b=x('ffmpeg',['-v','error','-i',f,'-ac','1','-ar','16000','-f','f32le','-'],{maxBuffer:1e9});return new Float32Array(b.buffer.slice(b.byteOffset,b.byteOffset+b.length))};
let seed=7;const rnd=()=>{seed=(seed*16807)%2147483647;return seed/2147483647};
const noisy=(a,snr)=>{let e=0;for(const v of a)e+=v*v;e=Math.sqrt(e/a.length)*10**(-snr/20);let y=0;const o=new Float32Array(a.length+6000);for(let i=0;i<o.length;i++){y=.7*y+(rnd()*2-1)*e;o[i]=(a[i-3000]||0)*.6+y}return o};
for(const v of ['sar','mad','ahm','sve']){const D={},F=fs.readdirSync(process.argv[2]||'/tmp/vl').filter(f=>f.startsWith(v)&&f.endsWith('.mp3')&&fs.statSync(f).size>500);for(const f of F.filter(f=>/_tr/.test(f)))L.add(D,f.split('_')[1],L.feats(noisy(pcm(f),30)),1);
 let n=0,ok=0,acc=0,bad=0,xn=0,xa=0,t=0,wr=[],dg=[],db=[];for(const f of F.filter(f=>/_te/.test(f))){const k=f.split('_')[1],U=L.feats(noisy(pcm(f),18)),t0=performance.now(),r=L.ask(U,D,/^s\d$/.test(k)?Object.assign(z=>/^s\d$/.test(z),{suit:1}):null);t=Math.max(t,performance.now()-t0);if(!r)continue;if(k[0]==='x'){xn++;if(L.ok(r)){xa++}db.push(r.d.toFixed(2)+'/'+r.gap.toFixed(2));continue}n++;const g=r.k===k;ok+=g;if(L.ok(r)){acc++;if(!g){bad++;}}if(!g)wr.push(k+'→'+r.k+' '+r.d.toFixed(2)+'/'+r.gap.toFixed(2));dg.push(r.d)}
 dg.sort((a,b)=>a-b);console.log(v,'toʻgʻri',ok,'/',n,'qabul',acc,'xato qabul',bad,'| begona gap qabul',xa,'/',xn,db.join(' '),'| ms',t.toFixed(0),'d50',dg[dg.length>>1]?.toFixed(2),'d90',dg[Math.floor(dg.length*.9)]?.toFixed(2),wr.join(', '))}
