# 1) suratdagi 468 nuqta -> bosh holati (burilish, masofa) va shakl farqi; 2) bosh setkasini shu odam nisbatlariga egish
import numpy as np,json,sys
from scipy.optimize import least_squares
from scipy.spatial.transform import Rotation as Ro
from scipy.spatial import cKDTree as KD
from scipy.interpolate import RBFInterpolator as RBF
from PIL import Image
z=dict(np.load('w0.npz'));Lu=z['Lu'][:468];a=np.array(json.load(open('la.json')))[:468,:2]*[1,-1]
C=np.array([0,1.64,.06]);X=Lu-C
def proj(q,X):
    Y=Ro.from_rotvec(q[:3]).apply(X);d=q[6];k=q[3]*d/(d-Y[:,2]);return np.c_[Y[:,0]*k+q[4],Y[:,1]*k+q[5]]
w=np.ones(468);w[np.abs(Lu[:,0])>.066]=.25
r=least_squares(lambda q:((proj(q,X)-a)*w[:,None]).ravel()/4600,[0,0,0,4600,a[:,0].mean(),a[:,1].mean(),1.6],bounds=([-.6]*3+[1000,-1e4,-1e4,1.0],[.6]*3+[9000,1e4,1e4,3]),x_scale=[.1,.1,.1,1000,100,100,1],loss='soft_l1',f_scale=.003);q=r.x
res=(a-proj(q,X))/q[3]*1e3;print('burilish gradus',np.degrees(q[:3]).round(1),'masofa',q[6].round(2),'farq mm oʻrtacha',np.linalg.norm(res,axis=1).mean().round(2))
for k in[33,263,133,362,159,145,105,334,6,4,2,98,327,61,291,0,17,152,172,397,234,454,10]:print(k,res[k].round(1),end=' ')
Rm=Ro.from_rotvec(q[:3]).as_matrix();Y=X@Rm.T;k=q[3]*q[6]/(q[6]-Y[:,2]);D=np.c_[(a-proj(q,X))/k[:,None],np.zeros(468)]@Rm  # kamera tekisligidagi siljish -> 3D
M=Lu*[-1,1,1];mi=KD(M).query(Lu)[1];D=.3*D+.7*(.5*D+.5*D[mi]*[-1,1,1])
np.save('q.npy',q)
# soch silueti: suratda fonni ajratib, tepa va yonlar
im=np.asarray(Image.open('ref_a.png').convert('RGB')).astype(int);bg=im[20:200,20:200].reshape(-1,3).mean(0);fg=np.abs(im-bg).sum(2)>70
Hq=z['Hq'];wl=np.unique(Hq.round(5),axis=0,return_inverse=True)[1].ravel()
def sil(P):
    p=proj(q,P-C);return p
p=sil(Hq);S_,E_=[Lu],[Lu+D]
# radial: yuz markazidan yuqoriga qaragan nurlar
c0=proj(q,np.array([[0,1.70,.06]])-C)[0];print()
for an in np.radians(np.arange(5,176,10)):
    u=np.array([np.cos(an),np.sin(an)]);rr=(p-c0)@u;tt=np.abs((p-c0)@[-u[1],u[0]]);m=(tt<25)&(rr>0);i=np.where(m)[0][rr[m].argmax()]
    t=np.arange(900.);xs=(c0[0]+u[0]*t).astype(int);ys=(-(c0[1]+u[1]*t)).astype(int);ok=(xs>0)&(xs<1580)&(ys>0)&(ys<1559);f=np.zeros(900,bool);f[ok]=fg[ys[ok],xs[ok]];rf=np.where(f)[0].max()
    dd=(rf-rr[i])/q[3]*.985;print(int(round(np.degrees(an))),round(dd*1e3,1),end='; ')
    if Hq[i][1]<1.70 : continue
    v=np.array([u[0]*dd,u[1]*dd,0])@Rm;S_.append(Hq[i][None]);E_.append((Hq[i]+v)[None])
print()
bk=Hq[(Hq[:,2]<-.05)];bk=bk[::max(1,len(bk)//50)];S_.append(bk);E_.append(bk)
nk=Hq[Hq[:,1]<1.53];nk=nk[::max(1,len(nk)//50)];S_.append(nk);E_.append(nk)
S=np.concatenate(S_);E=np.concatenate(E_);_,u=np.unique(S.round(4),axis=0,return_index=True);S,E=S[u],E[u]
f=RBF(S,E-S,kernel='linear',smoothing=8e-5);g=lambda P:P+f(P)
Hn=g(Hq);z['Hq']=Hn;
T=wl[z['Hi']];n=wl.max()+1;Pg=np.stack([np.bincount(wl,Hn[:,c])/np.bincount(wl) for c in range(3)],1);o=np.zeros_like(Pg);fn=np.cross(Pg[T[:,1]]-Pg[T[:,0]],Pg[T[:,2]]-Pg[T[:,0]]);[np.add.at(o,T[:,c],fn) for c in range(3)];z['Hn']=(o/np.maximum(np.linalg.norm(o,axis=1,keepdims=True),1e-12))[wl]
for sg,nme in((-1,'sR'),(1,'sL')):
    m=z['ev'][:,0]*sg>0;c=z['ev'][m].mean(0);ring=[33,133,159,145] if Lu[33,0]*sg>0 else [263,362,386,374];d=D[ring].mean(0);z['ev'][m]+=d;z[nme]=z[nme]+d;print(nme,(d*1e3).round(1))
z['iq']=g(z['iq']);z['Lu']=Lu+D;z['Hp']=Hn.copy();z['Lp']=z['Lu'].copy()
# bosh tabiiy turishi: suratlarda iyak biroz koʻtarilgan. Boʻyin atrofida ohista orqaga
PT=np.radians(float(sys.argv[1]) if len(sys.argv)>1 else 9);pv=np.array([0,1.545,.0])
def tik(P,full=False):
    t=np.ones(len(P)) if full else np.clip((P[:,1]-1.515)/.075,0,1);t=t*t*(3-2*t);a_=-PT*t;y=P[:,1]-pv[1];zz=P[:,2]-pv[2];return np.c_[P[:,0],pv[1]+y*np.cos(a_)-zz*np.sin(a_),pv[2]+y*np.sin(a_)+zz*np.cos(a_)]
z['Hq']=tik(Hn);z['iq']=tik(z['iq']);z['Lu']=tik(z['Lu'])
V2=z['Hq'];Pg=np.stack([np.bincount(wl,V2[:,c])/np.bincount(wl) for c in range(3)],1);o=np.zeros_like(Pg);fn=np.cross(Pg[T[:,1]]-Pg[T[:,0]],Pg[T[:,2]]-Pg[T[:,0]]);[np.add.at(o,T[:,c],fn) for c in range(3)];z['Hn']=(o/np.maximum(np.linalg.norm(o,axis=1,keepdims=True),1e-12))[wl]
for sg,nme in((-1,'sR'),(1,'sL')):
    m=z['ev'][:,0]*sg>0;c=z['ev'][m].mean(0)[None];d=(tik(c)-c)[0];z['ev'][m]+=d;z[nme]=z[nme]+d;print(nme,(z[nme]*1e3).round(1))
np.savez('w.npz',**z);z['Lu']=z['Lp']
print('yangi farq',np.linalg.norm((a-proj(q,z['Lu']-C))/q[3]*1e3,axis=1).mean())
