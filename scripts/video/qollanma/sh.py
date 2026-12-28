import cv2,sys,numpy as np
l=sys.argv[1]; R=[]; n0=int(sys.argv[3]) if len(sys.argv)>3 else 8
for n in sys.argv[2].split(','):
    v=cv2.VideoCapture(f'c/{l}_{n}.mp4'); N=int(v.get(7)); r=[]
    for k in range(n0):
        v.set(1,min(N-1,int(N*(k+.7)/n0))); f=v.read()[1]; r.append(cv2.resize(f,(230,485),interpolation=cv2.INTER_AREA))
    R.append(np.hstack(r))
cv2.imwrite('/tmp/s.jpg',np.vstack(R),[1,86])
