# Qotgan GLB boshini (model.glb) skeletli, mimikali boshga aylantiradi. python3 wrap.py model.glb adm_k.glb lu.json lr.json chiqish.glb
import sys,os;sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from g import *
from PIL import Image
from scipy.spatial import cKDTree as KD
from scipy.interpolate import RBFInterpolator as RBF
import cv2,io
F_U,F_R,LU,LR,OUT=sys.argv[1:6]
ju,Bu=load(F_U);P=ju['meshes'][0]['primitives'][0];A=P['attributes'];UV_=acc(ju,Bu,A['TEXCOORD_0']);UP=acc(ju,Bu,A['POSITION']).astype(float);UI=acc(ju,Bu,P['indices']).reshape(-1,3).astype(int)
v=ju['bufferViews'][ju['images'][0]['bufferView']];UT=np.asarray(Image.open(io.BytesIO(Bu[v['byteOffset']:v['byteOffset']+v['byteLength']])).convert('RGB')).astype(np.float32)
j,B=load(F_R);P=j['meshes'][0]['primitives'][0];A=P['attributes'];V,N_,UV,J,W=[acc(j,B,A[k]).copy() for k in('POSITION','NORMAL','TEXCOORD_0','JOINTS_0','WEIGHTS_0')];V=V.astype(float);I=acc(j,B,P['indices']).reshape(-1,3).astype(int)
nm=[j['nodes'][k]['name'] for k in j['skins'][0]['joints']]
lu,lr=np.array(json.load(open(LU))),np.array(json.load(open(LR)))
head=(UV[I][:,:,0].mean(1)>.5);isH=np.zeros(len(V),bool);isH[I[head]]=True
dom=J[np.arange(len(V)),W.argmax(1)];eyeV=np.isin(dom,[nm.index('REye'),nm.index('LEye')])&isH&(W.max(1)>200)
inn=isH&~eyeV&(UV[:,0]<.5+.5*.245)&(UV[:,1]>.58)          # ogʻiz ichi, tish, til
skin=isH&~eyeV&~inn
# --- nuqtalarning chuqurligi: old koʻrinishda eng oldingi sirt
def front(S,xy,r):
    t=KD(S[:,:2]);o=[]
    for q in xy:
        k=t.query_ball_point(q,r);k=k if k else [t.query(q)[1]];z=S[k,2];m=z>z.max()-.004;o.append(z[m].mean())
    return np.c_[xy,o]
uh=UP[UP[:,1]>.66]
# R sirti siyrak: uchburchaklardan nuqta olamiz
def samp(Vx,T,n,rng=np.random.default_rng(1)):
    a,b,c=Vx[T[:,0]],Vx[T[:,1]],Vx[T[:,2]];ar=np.linalg.norm(np.cross(b-a,c-a),axis=1);k=rng.choice(len(T),n,p=ar/ar.sum());r=rng.random((n,2));s=r.sum(1)>1;r[s]=1-r[s];w=np.c_[1-r.sum(1),r];return k,w,(Vx[T[k]]*w[:,:,None]).sum(1)
skT=I[skin[I].all(1)];_,_,rs=samp(V,skT,1500000)
Lu=front(uh[uh[:,2]>.0],lu[:468,:2],.0016);Lr=front(rs[rs[:,2]>.03],lr[:468,:2],.0016)
# --- oʻxshash almashtirish: masshtab + siljish
a,b=Lu-Lu.mean(0),Lr-Lr.mean(0);s=.95;tr=Lr.mean(0)-Lu.mean(0)*s;print('masshtab LSQ',(a*b).sum()/(a*a).sum(),'ishlatildi',s)
tr[1]=Lr[152,1]-Lu[152,1]*s+.004  # iyak joyi
f=lambda p:p*s+tr
U=f(UP);Lu=f(Lu);print('siljish',tr,'tepa',U[:,1].max(),'R tepa',V[skin,1].max())
# --- boshqaruv nuqtalari: yuz + kalla suyagi (nurlar)
Dd=Lu-Lr;nb=KD(Lr[:,:2]).query(Lr[:,:2],k=10)[1];dev=np.linalg.norm(Dd-np.median(Dd[nb],1),axis=1);print('chetga chiqqan',[(i,round(dev[i]*1e3,1)) for i in np.where(dev>.006)[0]])
keep=[i for i in range(468) if abs(Lr[i,0])<.066 and abs(Lu[i,0])<.066 and dev[i]<.006];
C0=np.array([0,1.69,.02]);Cu=np.array([0,f(np.array([0,.83,0]))[1],f(np.array([0,0,-.012]))[2]])
def ray(S,c,D):
    d=S-c;r=np.linalg.norm(d,axis=1);t=KD(d/r[:,None]);o=[]
    for q in D:k=t.query_ball_point(q,.05);o.append(np.percentile(r[k],80) if k else np.nan)
    return np.array(o)
D=[]
for el in np.radians(np.arange(-5,91,11)):
    for az in np.radians(np.arange(0,360,15)):
        q=np.array([np.cos(el)*np.sin(az),np.sin(el),np.cos(el)*np.cos(az)])
        if q[2]>.35 and el<.75: continue                       # yuz: nuqtalar bor
        if el<.25 and abs(q[0])>.8: continue                    # quloqlar
        D.append(q)
D=np.array(D);Hs=U[U[:,1]>f(np.array([0,.7,0]))[1]];r0=ray(rs,C0,D);r1=ray(Hs,Cu,D);ok=np.isfinite(r0)&np.isfinite(r1)
S_=np.r_[Lr[keep],C0+D[ok]*r0[ok,None]];E_=np.r_[Lu[keep],Cu+D[ok]*r1[ok,None]]
# quloqlar: tepa, past, chekka
def ear(S,sg,y0,y1):
    m=(S[:,1]>y0)&(S[:,1]<y1)&(S[:,0]*sg>0);q=S[m];x=q[:,0]*sg;e=q[x>np.percentile(x,99.3)];return e
for sg in(1,-1):
    yR=(1.585,1.685);eR=rs[(rs[:,0]*sg>.0765)&(rs[:,1]>1.60)&(rs[:,1]<1.70)&(rs[:,2]<.06)];y0=f(np.array([0,.765,0]))[1];y1=f(np.array([0,.83,0]))[1];w=f(np.array([.0855,0,0]))[0];eU=U[(U[:,0]*sg>w)&(U[:,1]>y0-.01)&(U[:,1]<y1)]
    for g in(lambda q:q[q[:,1].argmax()],lambda q:q[q[:,1].argmin()],lambda q:q[(q[:,0]*sg).argmax()],lambda q:q[q[:,2].argmin()]):
        S_=np.r_[S_,g(eR)[None]];E_=np.r_[E_,g(eU)[None]]
    print('quloq',eR.min(0).round(3),eR.max(0).round(3),eU.min(0).round(3),eU.max(0).round(3))
# boʻyin pasti qimirlamaydi
nk=V[skin&(V[:,1]<1.515)];nk=nk[::max(1,len(nk)//60)];S_=np.r_[S_,nk];E_=np.r_[E_,nk]
_,u=np.unique(S_.round(4),axis=0,return_index=True);S_,E_=S_[u],E_[u]
tps=RBF(S_,E_-S_,kernel='linear',smoothing=2e-5,neighbors=None);print('nuqta',len(S_))
# --- bosh setkasini 2 marta maydalash (vaznlar bilan)
def subdiv(V,UV,J,W,I):
    e={};nv,nu,nj,nw=[V],[UV],[J],[W];n=len(V);out=[];a=[]
    def mid(x,y):
        nonlocal n;k=(x,y) if x<y else (y,x)
        if k not in e:e[k]=n;n+=1;a.append(k)
        return e[k]
    for x,y,z in I:
        p,q,r=mid(x,y),mid(y,z),mid(z,x);out+=[(x,p,r),(p,y,q),(r,q,z),(p,q,r)]
    a=np.array(a);nv.append(V[a].mean(1));nu.append(UV[a].mean(1));full=np.zeros((len(a),len(nm)))
    for k in(0,1):
        for c in range(4):np.add.at(full,(np.arange(len(a)),J[a[:,k],c]),W[a[:,k],c]/2)
    o=np.argsort(-full,1)[:,:4];w=np.take_along_axis(full,o,1);w=w/w.sum(1,keepdims=True)*255;nj.append(o.astype(np.uint8));nw.append(w)
    return np.concatenate(nv),np.concatenate(nu),np.concatenate(nj),np.concatenate(nw),np.array(out)
def sub(m):
    T=I[m[I].all(1)];u,inv=np.unique(T,return_inverse=True);return V[u],UV[u],J[u],W[u].astype(float),inv.reshape(-1,3)
# choklarda UV har xil nuqta: bir xil joydagilar bir xil siljiydi, chunki siljish faqat joyga bogʻliq
Hv,Hu,Hj,Hw,Hi=sub(skin)
for _ in range(2):Hv,Hu,Hj,Hw,Hi=subdiv(Hv,Hu,Hj,Hw,Hi)
print('bosh',len(Hv),len(Hi))
wl=np.unique(Hv.round(5),axis=0,return_inverse=True)[1].ravel();G=lambda x:np.stack([np.bincount(wl,x[:,c])/np.bincount(wl) for c in range(x.shape[1])],1)
Pg=G(Hv);Tg=wl[Hi];Tg=Tg[(Tg[:,0]!=Tg[:,1])&(Tg[:,1]!=Tg[:,2])&(Tg[:,0]!=Tg[:,2])]
from scipy.sparse import coo_matrix,diags
e=np.concatenate([Tg[:,[0,1]],Tg[:,[1,2]],Tg[:,[2,0]]]);e=np.r_[e,e[:,::-1]];n=len(Pg);M=coo_matrix((np.ones(len(e)),(e[:,0],e[:,1])),shape=(n,n)).tocsr();M.data[:]=1;M=diags(1/np.asarray(M.sum(1)).ravel())@M
# maydalangan setka silliqlansin (burchaklik yoʻqolsin): koʻz qovogʻi va lab chetidan tashqari
def normals(Q,T):
    f_=np.cross(Q[T[:,1]]-Q[T[:,0]],Q[T[:,2]]-Q[T[:,0]]);o=np.zeros_like(Q);[np.add.at(o,T[:,c],f_) for c in range(3)];return o/np.maximum(np.linalg.norm(o,axis=1,keepdims=True),1e-12)
Q=Pg+tps(Pg)
Un=np.zeros_like(U);fn=np.cross(U[UI[:,1]]-U[UI[:,0]],U[UI[:,2]]-U[UI[:,0]]);[np.add.at(Un,UI[:,c],fn) for c in range(3)];Un/=np.maximum(np.linalg.norm(Un,axis=1,keepdims=True),1e-12)
hT=UI[(U[UI][:,:,1]>f(np.array([0,.69,0]))[1]).all(1)];k_,w_,Sp=samp(U,hT,2500000);Sn=(Un[hT[k_]]*w_[:,:,None]).sum(1);Su=(UV_[hT[k_]]*w_[:,:,None]).sum(1);
c_=UT[(Su[:,1]*2048).astype(int)%2048,(Su[:,0]*2048).astype(int)%2048];teri=(c_[:,0]-c_[:,2]>28)|(Sp[:,1]>1.615);Sp,Sn,Su=Sp[teri],Sn[teri],Su[teri]   # yoqa va pidjak bosh sirti emas
kd=KD(Sp)
# koʻz kosasi, ogʻiz va burun teshigi chekkasi erkin qoladi
EYE=[[33,246,161,160,159,158,157,173,133,155,154,153,145,144,163,7],[263,466,388,387,386,385,384,398,362,382,381,380,374,373,390,249]];LIP=[78,191,80,81,82,13,312,311,310,415,308,324,318,402,317,14,87,178,88,95]
ey=np.array([Lu[e_].mean(0) for e_ in EYE]);lip=Lu[LIP]
def mask(Q):
    w=np.ones(len(Q))
    for c,e_ in zip(ey,EYE):
        rx=np.ptp(Lu[e_][:,0])/2;r=np.hypot((Q[:,0]-c[0])/(rx*1.25),(Q[:,1]-c[1])/(rx*.85));w*=np.where(Q[:,2]>c[2]-.05,np.clip((r-.75)/.5,0,1),1)
    dl=KD(lip).query(Q)[0];w*=np.clip((dl-.002)/.006,0,1)
    yb=np.where(Q[:,2]<.02,1.59,1.548);w*=np.clip((Q[:,1]-yb)/.014,0,1)                   # boʻyin yoqa ichiga kiradi
    w*=1-np.clip((np.abs(Q[:,0])-.0745)/.004,0,1)*(Q[:,1]<1.70)*.75  # quloq chigʻanogʻi
    return w
for it in range(6):
    d,k=kd.query(Q,k=12);nq=normals(Q,Tg);dt=(Sn[k]*nq[:,None]).sum(2);b_=np.where(dt>.2,d,9).argmin(1);ii=np.arange(len(Q));t=Sp[k[ii,b_]];g=(np.where(dt>.2,d,9)[ii,b_]<.02)
    dl=(t-Q)*(mask(Q)*g)[:,None]*.8
    for _ in range(max(1,10-it*2)):dl=.5*dl+.5*(M@dl)
    Q=Q+dl
    lap=M@Q-Q;Q=Q+lap*.35*np.clip(mask(Q)+.15,0,1)[:,None]
d=kd.query(Q)[0];m=mask(Q)>.9;print('sirtgacha masofa mm: oʻrtacha %.2f, 95%% %.2f'%(d[m].mean()*1e3,np.percentile(d[m],95)*1e3))
Hq=Q[wl];Hn=normals(Q,Tg)[wl]
# --- koʻz soqqasi va ogʻiz ichi
ev,eu,ej,ew,ei=sub(eyeV);iv,iu,ij,iw,ii_=sub(inn);iq=iv+tps(iv)
shift={}
for sg,nme in((-1,'REye'),(1,'LEye')):
    m=ev[:,0]*sg>0;c=ev[m].mean(0);rim=Pg[(np.hypot(Pg[:,0]-c[0],Pg[:,1]-c[1])<.02)&(Pg[:,2]>c[2]-.008)];id_=KD(Pg).query(rim)[1];dd=(Q[id_]-Pg[id_]).mean(0);tgt=ey[0 if ey[0][0]*sg>0 else 1];dd[:2]=tgt[:2]-c[:2];shift[nme]=dd;ev[m]+=dd;print(nme,'siljish mm',(dd*1e3).round(1))
np.savez('w.npz',Hq=Hq,Hn=Hn,Hu=Hu,Hi=Hi,ev=ev,eu=eu,ei=ei,iq=iq,iu=iu,ii=ii_,Hj=Hj,Hw=Hw,ej=ej,ew=ew,ij=ij,iw=iw,Sp=Sp,Su=Su,Lu=Lu,rim=0,sR=shift['REye'],sL=shift['LEye'],UT=UT.astype(np.uint8),Sn=Sn)
