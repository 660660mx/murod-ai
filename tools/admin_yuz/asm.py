# bosh + kostyumli tana -> bitta GLB (hozirgi 3D ofis dvigateli tushunadigan tuzilishda). python3 asm.py adm_k.glb chiqish.glb
import sys,os;sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from g import *
from PIL import Image
from scipy import ndimage as nd
z=np.load('w.npz');j,B=load(sys.argv[1]);P=j['meshes'][0]['primitives'][0];A=P['attributes'];V,N_,UV,J,W=[acc(j,B,A[k]) for k in('POSITION','NORMAL','TEXCOORD_0','JOINTS_0','WEIGHTS_0')];I=acc(j,B,P['indices']).reshape(-1,3).astype(int)
body=I[UV[I][:,:,0].mean(1)<=.5];u,inv=np.unique(body,return_inverse=True);bi=inv.reshape(-1,3)
def nrm(v,t):
    n=np.zeros_like(v);q=np.cross(v[t[:,1]]-v[t[:,0]],v[t[:,2]]-v[t[:,0]]);[np.add.at(n,t[:,c],q) for c in range(3)];return n/np.maximum(np.linalg.norm(n,axis=1,keepdims=True),1e-12)
def q8(w):
    w=np.asarray(w,float);w=w/w.sum(1,keepdims=True)*255;o=np.floor(w).astype(int);r=255-o.sum(1);o[np.arange(len(o)),o.argmax(1)]+=r;return o.astype(np.uint8)
nq=[j['nodes'][k]['name'] for k in j['skins'][0]['joints']];qw=np.clip((z['Hw']*np.isin(z['Hj'],[nq.index('REyeBlinkTop'),nq.index('LEyeBlinkTop')])).sum(1)/255*1.3,0,1)[:,None];Hn=z['Hn']*(1-qw)+np.array([0,.12,.99])*qw;Hn/=np.linalg.norm(Hn,axis=1,keepdims=True)   # yumilganda qovoq yorugʻ koʻrinsin
HQ=z['Hq'].copy();HQ[:,1]-=qw[:,0]*.0013;iq=z['iq'].copy();iq[:,2]-=.0028
bv_=V[u].copy();
# yoqa boʻyinga mos: bosh torroq yoqaga kirib ketmasin
col=(bv_[:,1]>1.49)&(np.abs(bv_[:,0])<.085);bv_[col,0]*=1.05;bv_[col,2]=(bv_[col,2]-.0)*1.04
ogn=nrm(z['iq'],z['ii'])*.45+np.array([0,0,1.])   # ogʻiz ichiga orqadagi koʻk chiroq tushmasin
VV=np.r_[bv_,HQ,z['ev'],iq].astype(np.float32);NN=np.r_[N_[u],Hn,nrm(z['ev'],z['ei']),ogn/np.linalg.norm(ogn,axis=1,keepdims=True)].astype(np.float32);UU=np.r_[UV[u],z['Hu'],z['eu'],z['iu']].astype(np.float32);JJ=np.r_[J[u],z['Hj'],z['ej'],z['ij']].astype(np.uint8);WW=np.r_[q8(W[u]),q8(z['Hw']),q8(z['ew']),q8(z['iw'])]
o1=len(u);o2=o1+len(z['Hq']);o3=o2+len(z['ev']);II=np.r_[bi,z['Hi']+o1,z['ei']+o2,z['ii']+o3]
# suyak: koʻz soqqasi markazi bilan koʻz suyagi birga siljiydi
nm=[j['nodes'][k]['name'] for k in j['skins'][0]['joints']];ib=acc(j,B,j['skins'][0]['inverseBindMatrices']).reshape(-1,4,4).copy();par={c:i for i,n in enumerate(j['nodes']) for c in n.get('children',[])}
for n,s in(('REye',z['sR']),('LEye',z['sL'])):
    k=nm.index(n);G=np.linalg.inv(ib[k].T.astype(float));G[:3,3]+=s;ib[k]=np.linalg.inv(G).T;nd_=j['skins'][0]['joints'][k];Pk=nm.index(j['nodes'][par[nd_]]['name']);Gp=np.linalg.inv(ib[Pk].T.astype(float));d=np.linalg.inv(Gp[:3,:3])@s;t=np.array(j['nodes'][nd_].get('translation',[0,0,0]))+d;j['nodes'][nd_]['translation']=t.tolist()
# ranglar: qora kostyum, toʻq qizil galstuk, qoʻl terisi yuzga mos
a=np.asarray(Image.open('rb_tex.png')).astype(np.float32).copy();bd=a[:,:2048];L=bd.mean(2);sat=bd[...,2]-bd[...,0];navy=(sat>4)&(L<110);m=nd.gaussian_filter(navy.astype(np.float32),1.2)[...,None];g=(L[...,None]*.80+3)*np.array([.96,.97,1.08]);bd=bd*(1-m)+g*m
f=np.asarray(Image.open('face0.png').resize((2048,2048),Image.LANCZOS)).astype(np.float32);yy=np.arange(2048)[:,None]*np.ones((1,2048));hand=(yy>1660)&(bd[...,0]-bd[...,2]>35)&(bd[...,1]>60)
ref=np.median(f[900:1000,400:520].reshape(-1,3),0);hr=np.median(bd[hand],0);hm=nd.gaussian_filter(hand.astype(np.float32),2)[...,None];bd=bd*(1-hm)+np.clip(bd*(ref*.93/hr),0,250)*hm;print('teri',ref,'qoʻl',hr)
tie=(yy>1700)&(bd[...,0]-bd[...,1]>45)&(bd[...,1]<60);bd=np.where(tie[...,None],bd*np.array([.82,.75,.85]),bd)
H=a[:,2048:];blk=f.sum(2)<6;H=np.where((blk&(H.mean(2)>95))[...,None],H*np.array([.80,.78,.76]),H);H=np.where(blk[...,None],H,f);_y,_x=np.mgrid[0:2048,0:2048];_r=np.hypot(_x-(884-700)*2048/700,_y-652*2048/700);_w=np.clip((40-_r)/5,0,1)[...,None];H=H*(1-_w)+H*np.array([.62,.46,.34])*_w
a=np.concatenate([bd,H],1).clip(0,255).astype(np.uint8)
def old(i):v=j['bufferViews'][j['images'][i]['bufferView']];return Image.open(io.BytesIO(B[v['byteOffset']:v['byteOffset']+v['byteLength']])).convert('RGB')
def web(i,q):o=io.BytesIO();i.save(o,'WEBP',quality=q,method=6);return o.getvalue()
n1=np.asarray(old(1)).copy();s=n1.shape[0];fm=np.asarray(Image.fromarray((~blk*255).astype(np.uint8)).resize((s,s)))>128
lu=nd.gaussian_filter(np.asarray(Image.fromarray(f.astype(np.uint8)).convert('L').resize((s,s),Image.LANCZOS)).astype(float),.8);lu-=nd.gaussian_filter(lu,5);gy,gx=np.gradient(lu);nn=np.stack([128-gx*2.2,128+gy*2.2,np.full_like(lu,252)],2);H1=n1[:,s:];H1[fm]=nn[fm].clip(60,255);n1[:,s:]=H1
im=[web(Image.fromarray(a),90),web(Image.fromarray(n1),84),web(old(2),76)]
D=b'';bv,ac=[],[]
def raw(r):
    global D;D+=b'\0'*(-len(D)%4);bv.append({'buffer':0,'byteOffset':len(D),'byteLength':len(r)});D+=r;return len(bv)-1
def add(x,ct,ty,**k):ac.append({'bufferView':raw(x.tobytes()),'byteOffset':0,'componentType':ct,'count':len(x),'type':ty,**k});return len(ac)-1
at={'POSITION':add(VV,5126,'VEC3',min=VV.min(0).tolist(),max=VV.max(0).tolist()),'NORMAL':add(NN,5126,'VEC3'),'TEXCOORD_0':add(UU,5126,'VEC2'),'JOINTS_0':add(JJ,5121,'VEC4'),'WEIGHTS_0':add(WW,5121,'VEC4',normalized=True)}
ix=add(II.astype(np.uint16).ravel(),5123,'SCALAR');ibx=add(ib.reshape(-1,16).astype(np.float32),5126,'MAT4');oi=j['images'];j['images']=[{'mimeType':'image/webp','bufferView':raw(x)} for x in im]
j['meshes']=[{'name':'LOD0','primitives':[{'attributes':at,'indices':ix,'mode':4,'material':0}]}];j['skins'][0]['inverseBindMatrices']=ibx;j['accessors']=ac;D+=b'\0'*(-len(D)%4);j['bufferViews']=bv;j['buffers']=[{'byteLength':len(D)}];j.setdefault('extras',{})['manba']='Bosh: loyiha egasi bergan model.glb; tana va skelet: Microsoft Rocketbox, MIT License, (c) 2020 Microsoft'
K=json.dumps(j,separators=(',',':')).encode();K+=b' '*(-len(K)%4);open(sys.argv[2],'wb').write(struct.pack('<III',0x46546C67,2,28+len(K)+len(D))+struct.pack('<II',len(K),0x4E4F534A)+K+struct.pack('<II',len(D),0x004E4942)+D);print(len(II),'uchburchak',len(VV),'nuqta',os.path.getsize(sys.argv[2])//1024,'KB');Image.fromarray(a).save('at.png',compress_level=1);wr('pv.glb',VV,NN,UU,II,'at.png')
