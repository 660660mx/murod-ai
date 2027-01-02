# foydalanuvchi bergan pult rasmidan tekis ekran teksturalari
import cv2,numpy as np,glob,sys
from PIL import Image
I=cv2.cvtColor(cv2.imread(glob.glob('/root/.claude/uploads/*/eb7e64b7-*')[0]),cv2.COLOR_BGR2RGB);O='/home/user/go108/server/jonli/ofis/'
def sv(a,n,q=86):Image.fromarray(a).save(O+n,quality=q,method=6)
W,H=1472,368;u,v=np.meshgrid(np.linspace(0,1,W),np.linspace(0,1,H));b=1-(2*u-1)**2
x=121+(1555-121)*u;yt=30+32*b;yb=358+22*b;y=yt+(yb-yt)*v;sv(cv2.remap(I,x.astype(np.float32),y.astype(np.float32),cv2.INTER_CUBIC),'pult.webp')
Q=[[(40,394),(316,412),(376,562),(104,604)],[(344,408),(590,414),(617,556),(388,568)],[(610,414),(1070,414),(1046,556),(638,556)],[(1094,414),(1336,408),(1291,568),(1058,556)],[(1368,414),(1638,394),(1580,606),(1306,562)]]
w,h=352,208;A=np.zeros((h,w*5,3),np.uint8)
for i,q in enumerate(Q):
    d=np.float32([[0,0],[w,0],[w,h],[0,h]]);A[:,i*w:(i+1)*w]=cv2.warpPerspective(I,cv2.getPerspectiveTransform(np.float32(q),d),(w,h),flags=cv2.INTER_CUBIC)
sv(A,'planshet.webp')
# server shkafi oldi: tekis qismi
S=I[668:868,150:1520];sv(cv2.resize(S,(1152,168),interpolation=cv2.INTER_AREA),'server.webp')
c=np.vstack([cv2.resize(cv2.imread(O+n)[...,::-1],(1472,t)) for n,t in(('pult.webp',368),('planshet.webp',174),('server.webp',215))]);Image.fromarray(c).save('sh/s.png')
