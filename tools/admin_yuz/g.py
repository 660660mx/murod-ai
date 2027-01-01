import struct,json,io,numpy as np
T={5126:np.float32,5121:np.uint8,5123:np.uint16,5125:np.uint32};N={'SCALAR':1,'VEC2':2,'VEC3':3,'VEC4':4,'MAT4':16}
def load(f):
    b=open(f,'rb').read();n=struct.unpack('<I',b[12:16])[0];return json.loads(b[20:20+n]),b[28+n:]
def acc(j,B,i):
    a=j['accessors'][i];v=j['bufferViews'][a['bufferView']];return np.frombuffer(B,T[a['componentType']],a['count']*N[a['type']],v.get('byteOffset',0)+a.get('byteOffset',0)).reshape(a['count'],-1)
def wr(f,V,N,UV,I,png,mime='image/png'):
    D=b'';bv=[];ac=[]
    def add(a,ct,ty,**k):
        nonlocal D;r=a.tobytes();D+=b'\0'*(-len(D)%4);bv.append({'buffer':0,'byteOffset':len(D),'byteLength':len(r)});D+=r;ac.append({'bufferView':len(bv)-1,'componentType':ct,'count':len(a),'type':ty,**k});return len(ac)-1
    V=V.astype(np.float32);p=add(V,5126,'VEC3',min=V.min(0).tolist(),max=V.max(0).tolist());n=add(N.astype(np.float32),5126,'VEC3');u=add(UV.astype(np.float32),5126,'VEC2');i=add(I.astype(np.uint32).ravel(),5125,'SCALAR')
    r=open(png,'rb').read();D+=b'\0'*(-len(D)%4);bv.append({'buffer':0,'byteOffset':len(D),'byteLength':len(r)});D+=r;D+=b'\0'*(-len(D)%4)
    j={'asset':{'version':'2.0'},'scene':0,'scenes':[{'nodes':[0]}],'nodes':[{'mesh':0}],'meshes':[{'primitives':[{'attributes':{'POSITION':p,'NORMAL':n,'TEXCOORD_0':u},'indices':i,'material':0}]}],'materials':[{'doubleSided':True,'pbrMetallicRoughness':{'baseColorTexture':{'index':0},'metallicFactor':0,'roughnessFactor':.7}}],'textures':[{'source':0}],'images':[{'mimeType':mime,'bufferView':len(bv)-1}],'bufferViews':bv,'accessors':ac,'buffers':[{'byteLength':len(D)}]}
    J=json.dumps(j).encode();J+=b' '*(-len(J)%4);open(f,'wb').write(struct.pack('<III',0x46546C67,2,28+len(J)+len(D))+struct.pack('<II',len(J),0x4E4F534A)+J+struct.pack('<II',len(D),0x004E4942)+D)
def rb():
    j,B=load('/home/user/go108/server/jonli/adm_k.glb');P=j['meshes'][0]['primitives'][0];A=P['attributes'];V,N_,UV,J,W=[acc(j,B,A[k]) for k in('POSITION','NORMAL','TEXCOORD_0','JOINTS_0','WEIGHTS_0')];I=acc(j,B,P['indices']).reshape(-1,3).astype(int);return j,B,V,N_,UV,J,W,I
