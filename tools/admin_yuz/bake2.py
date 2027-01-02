import sys;sys.path.insert(0,'.')
from g import *
from PIL import Image
import cv2
from scipy.spatial import cKDTree as KD
import os,time;z=np.load('w0.npz');z2=np.load('w.npz');S=int(os.environ.get('S',1024));t0=time.time()
def raster(uv,T,attrs,S):
    """uchburchaklarni atlas teksellariga yoyish: har tekselga atribut"""
    im=np.zeros((S,S,attrs.shape[1]),np.float32);ok=np.zeros((S,S),bool);p=uv*S-.5
    for t in T:
        a,b,c=p[t];x0,y0=np.floor(np.minimum(np.minimum(a,b),c)).astype(int);x1,y1=np.ceil(np.maximum(np.maximum(a,b),c)).astype(int);x0,y0=max(x0,0),max(y0,0);x1,y1=min(x1,S-1),min(y1,S-1)
        if x1<x0 or y1<y0:continue
        X,Y=np.meshgrid(np.arange(x0,x1+1),np.arange(y0,y1+1));d=(b[0]-a[0])*(c[1]-a[1])-(c[0]-a[0])*(b[1]-a[1])
        if abs(d)<1e-9:continue
        w1=((X-a[0])*(c[1]-a[1])-(c[0]-a[0])*(Y-a[1]))/d;w2=((b[0]-a[0])*(Y-a[1])-(X-a[0])*(b[1]-a[1]))/d;w0=1-w1-w2;m=(w0>=-.02)&(w1>=-.02)&(w2>=-.02)
        if not m.any():continue
        A=attrs[t];im[Y[m],X[m]]=w0[m,None]*A[0]+w1[m,None]*A[1]+w2[m,None]*A[2];ok[Y[m],X[m]]=True
    return im,ok
_j,_b=load('/home/user/go108/server/jonli/adm_k.glb');NM=[_j['nodes'][q]['name'] for q in _j['skins'][0]['joints']];QT=[NM.index('REyeBlinkTop'),NM.index('LEyeBlinkTop')];QW=(z['Hw']*np.isin(z['Hj'],QT)).sum(1)/z['Hw'].sum(1);hu=z['Hu'].copy();hu[:,0]=(hu[:,0]-.5)*2;im,ok=raster(hu,z['Hi'],np.c_[z['Hq'],z['Hn'],QW],S);P=im[ok][:,:3];Nr=im[ok][:,3:6]
print('raster',time.time()-t0,len(P));sel=z['Sp'][:,1]>1.5;kd=KD(z['Sp'],balanced_tree=False,compact_nodes=False);print('kd',time.time()-t0);d,k=kd.query(P,k=6,workers=-1,eps=.2,distance_upper_bound=.03);print('q',time.time()-t0);bad=~np.isfinite(d[:,5]);k[bad]=0;d=np.where(np.isfinite(d),d,.05);dt=(z['Sn'][k]*Nr[:,None]).sum(2);b=np.where(dt>.1,d,d+.01);o=np.argsort(b,1)[:,:3];k=np.take_along_axis(k,o,1);w=1/(np.take_along_axis(b,o,1)+2e-5);w/=w.sum(1,keepdims=True);uv=(z['Su'][k]*w[:,:,None]).sum(1)
jump=np.ptp(z['Su'][k],axis=1).max(1)>.01;uv[jump]=z['Su'][k[jump,0]]
UT=z['UT'].astype(np.float32);n_=len(uv);pad=(-n_)%1024;uv=np.r_[uv,np.zeros((pad,2))];col=cv2.remap(UT,(uv[:,0]*UT.shape[1]-.5).astype(np.float32).reshape(-1,1024)%2048,(uv[:,1]*UT.shape[0]-.5).astype(np.float32).reshape(-1,1024),cv2.INTER_CUBIC).reshape(-1,3)[:n_].clip(0,255)
T=np.zeros((S,S,3),np.float32);T[ok]=col;np.save('pos.npy',im);np.save('ok.npy',ok);far=np.zeros((S,S),np.float32);far[ok]=d[:,0];np.save('far.npy',far)

# boʻyin: yuz terisi rangida davom etadi; choklar tashqariga yoyiladi
hole=np.zeros((S,S),bool);y=np.zeros((S,S));y[ok]=P[:,1];zz=np.zeros((S,S));zz[ok]=P[:,2];hole[ok]=bad|(d[:,0]>.006)
from scipy import ndimage as nd
skin_=ok&~hole&(T[...,0]-T[...,2]>28);sat=T[...,0]-T[...,2];xx=np.zeros((S,S));xx[ok]=P[:,0];cloth=ok&(y<1.625)&(sat<50)&((T.sum(2)>400)|(zz<.03)&(y<1.60));hole|=nd.binary_dilation(cloth,iterations=S//90)&ok&(y<1.62)&((zz<.045)|(y<1.56))
ref=np.median(T[ok&~hole&(y>1.56)&(y<1.60)&(np.abs(xx)>.045)&(zz<.05)&(sat>45)],0);print('boʻyin rangi',ref)
src=ok&~hole;idx=nd.distance_transform_edt(~src,return_distances=False,return_indices=True);F=T[idx[0],idx[1]]
bl=cv2.GaussianBlur(F,(0,0),S/60);low=np.clip((1.556-y)/.02,0,1)*ok*(zz>-.2);low=np.maximum(low,nd.gaussian_filter(hole.astype(np.float32),S/300)*hole);low=low[...,None]
rng=np.random.default_rng(3);nz=nd.gaussian_filter(rng.normal(0,1,(S,S)),.8)[...,None]*3.5
fill=ref*.95+nz;hair=bl.sum(2)<230;fill=np.where(hair[...,None],F,fill);T=np.where(ok[...,None],F*(1-low)+fill*low,F)
# --- yuqori sifatli suratdan yuz, soqol va chakka sochi
import json;from scipy.spatial.transform import Rotation as Ro;from scipy.interpolate import RBFInterpolator as RBF
im2,_=raster(hu,z['Hi'],np.c_[z2['Hp'],z2['Hq']],S);P2=np.zeros((S,S,3));P2[ok]=im2[ok][:,:3];q_=np.load('q.npy');C=np.array([0,1.64,.06]);Rm=Ro.from_rotvec(q_[:3]).as_matrix()
cam=lambda X:(X-C)@Rm.T
def ty(X):Y=cam(X);return np.c_[np.arctan2(Y[:,0],Y[:,2]+.045)*.11,Y[:,1]]
lb=np.array(json.load(open('lb.json')))[:468,:2]+[560,60];L2=z2['Lp'][:468];A_=[ty(L2)];B_=[lb]
er=P2[ok&(np.abs(P2[...,0])>.0785)&(y<1.697)&(y>1.625)&(zz<.045)&(zz>-.02)]
for sg,x0,x1 in((-1,612,705),(1,1395,1282)):
    e=ty(er[er[:,0]*sg>0]);u0,u1=np.percentile(e[:,0]*sg,[97,3]);v0,v1=np.percentile(e[:,1],[97,3]);A_.append(np.array([[u0*sg,v0],[u0*sg,v1],[u1*sg,v0],[u1*sg,v1]]));B_.append(np.array([[x0,285],[x0,485],[x1,285],[x1,485]]));print('quloq burchagi',np.degrees([u0/.11,u1/.11]).round())
top=cam(P2[ok])[:,1].max()
for sg,x0 in((-1,500),(1,1500)):
    for yy_,v in((top-.02,90),(top-.07,210),(top-.11,360)):A_.append(np.array([[sg*np.radians(135)*.11,yy_]]));B_.append(np.array([[x0,v]]))
for th,x in((-40,790),(0,975),(40,1160)):A_.append(np.array([[np.radians(th)*.11,top-.002]]));B_.append(np.array([[x,16 if th==0 else 60]]))
A_=np.concatenate(A_);B_=np.concatenate(B_);mp=RBF(A_,B_,kernel='linear',smoothing=1e-5,neighbors=60)
px=P2[ok];t_=ty(px);SB=np.asarray(Image.open('ref_bf.png').convert('RGB')).astype(np.float32);G_=np.unique((t_/.0008).round().astype(int),axis=0,return_inverse=True);uv_=mp(G_[0]*.0008)[G_[1].ravel()]
def samp(uv):n=len(uv);p=(-n)%1024;u=np.r_[uv,np.zeros((p,2))].astype(np.float32).reshape(-1,1024,2);return cv2.remap(SB,u[...,0],u[...,1],cv2.INTER_CUBIC).reshape(-1,3)[:n].clip(0,255)
# kvantlash izsiz: silliqlab olamiz
M2=np.zeros((S,S,2),np.float32);M2[ok]=uv_;wk=cv2.GaussianBlur(ok.astype(np.float32),(0,0),2.2);M2=cv2.GaussianBlur(M2,(0,0),2.2)/np.maximum(wk,1e-3)[...,None];uv_=M2[ok];nw=samp(uv_)
# ensa va tepa sochi: girdob markazidan
Y_=cam(px);d_=Y_-np.array([0,.06,-.05]);d_/=np.linalg.norm(d_,axis=1,keepdims=True);ph=np.arccos(d_[:,1].clip(-1,1));az=np.arctan2(d_[:,0],-d_[:,2]);rr=ph/np.radians(100)*300;sc=samp(np.c_[(245+rr*np.sin(az)*.72).clip(35,440),(140+rr*np.cos(az)).clip(25,470)])
th=np.abs(t_[:,0]/.11);yc=Y_[:,1];sm=lambda a,b,x:(lambda t:t*t*(3-2*t))(np.clip((x-a)/(b-a),0,1))
wb=sm(np.radians(112),np.radians(92),th)*sm(top-.012,top-.03,yc);hb=sm(1.655,1.69,y[ok]-.25*(zz[ok]<-.03)*0+np.where(zz[ok]<-.02,.035,0))
# peshana va old soch: toʻgʻridan-toʻgʻri old suratdan (shakli aniq)
SA=cv2.GaussianBlur(np.asarray(Image.open('ref_a.png').convert('RGB')).astype(np.float32),(0,0),.8);k_=q_[3]*q_[6]/(q_[6]-Y_[:,2]);ua=np.c_[Y_[:,0]*k_+q_[4],-(Y_[:,1]*k_+q_[5])]
Nc=(im2[ok][:,:3]*0);SB_=SB;SB=SA;na=samp(ua);SB=SB_
br=ty(L2)[[105,334,9],1].mean();wa=sm(br+.008,br+.024,yc)*sm(np.radians(66),np.radians(46),th);fz=(wa>.05)&(yc<br+.035)&(th<.5);cm=np.median(nw[fz],0)/np.median(na[fz],0);print('rang mosligi',cm)
bgm=(np.abs(na-np.array(SA[30:150,30:150].reshape(-1,3).mean(0))).sum(1)<60);wa=wa*~bgm;WA=np.zeros((S,S),np.float32);WA[ok]=wa;WA=cv2.GaussianBlur(WA,(0,0),S/340);wa=np.minimum(WA[ok],np.where(bgm,0,1));nw=nw*(1-wa[:,None])+(na*cm).clip(0,255)*wa[:,None];wb=np.maximum(wb,wa)
toz=T[ok];N_w=nw*wb[:,None]+np.where(hb[:,None]>0,sc*hb[:,None]+toz*(1-hb[:,None]),toz)*(1-wb[:,None])
yl=sm(1.553,1.572,y[ok]+np.clip(.075-zz[ok],0,.05)*-.35);N_w=N_w*yl[:,None]+toz*(1-yl[:,None]);T[ok]=N_w;Image.fromarray(T.clip(0,255).astype(np.uint8)).resize((1024,1024)).save('f_s.png')
yn=np.zeros((S,S));yn[ok]=im2[ok][:,4];xn=np.zeros((S,S));xn[ok]=im2[ok][:,3];ref=np.median(T[ok&(np.abs(xx)>.03)&(np.abs(xx)<.055)&(y>1.62)&(y<1.65)&(zz>.05)],0);print('yuz rangi',ref)
# quloq: eski atlasdagi quloq rasmi, rangi shu odam terisiga moslangan
R=np.asarray(Image.open('rb_tex.png').crop((2048,0,4096,2048)).resize((S,S),Image.LANCZOS)).astype(np.float32);em=ok&(np.abs(xx)>.0785)&(y<1.697)&(y>1.625)&(zz<.045)&(zz>-.02);ew=nd.gaussian_filter(nd.binary_closing(em,iterations=S//150).astype(np.float32)*ok,S/300)[...,None]
Lr_=R.mean(2);lr=np.clip(Lr_/np.percentile(Lr_[em],72),.42,1.06)[...,None];tone=ref*lr**np.array([.85,1.05,1.12]);T=T*(1-ew)+np.clip(tone,0,250)*ew
# qovoq: boʻyalgan koʻz oʻrniga teri
from matplotlib.path import Path as MP
EYE=[[33,246,161,160,159,158,157,173,133,155,154,153,145,144,163,7],[263,466,388,387,386,385,384,398,362,382,381,380,374,373,390,249]];lm=np.zeros((S,S),bool);Lu=z2['Lu']
for e in EYE:
    q=Lu[e][:,:2];c=q.mean(0);m=np.zeros((S,S),bool);s=ok&(np.hypot(xn-c[0],yn-c[1])<.03)&(zz>c[1]*0+.03);m[s]=MP(c+(q-c)*[1.02,1.10]).contains_points(np.c_[xn[s],yn[s]]);lm|=m
qv=np.zeros((S,S),np.float32);qv[ok]=im[ok][:,6];dist=nd.distance_transform_edt(~lm);rim=np.exp(-(dist/(S/500))**2)*(~lm)      # kiprik chizigʻi qoladi
k_=np.clip(np.maximum(np.clip((qv-.02)/.16,0,1)*.78*(1-rim*.75),lm*1.),0,1);k_=nd.gaussian_filter(k_,S/900)*ok;lid=ref*np.array([.95,.93,.93])+nz*.8;T=T*(1-k_[...,None])+lid*k_[...,None];print('qovoq',(k_>.5).sum())
T=T*np.array([.97,.95,.94])
Z=np.zeros((S,S,3),np.float32);reach=nd.binary_dilation(ok,iterations=S//100);Z[reach]=T[reach].clip(1,255)
Image.fromarray(Z.astype(np.uint8)).save('face0.png')
