package uz.m1.core

/** GLSL ES 3.00 shaderlari. Chiqish ranglari oldindan alfaga ko'paytirilgan. */
object Shaders {
    const val MAX_TIPS = 10

    /** Sifat darajasiga qarab soya namunalari soni kod ichiga yoziladi. 0 — soya xaritasi yo'q. */
    private fun head(samples: Int) = """#version 300 es
precision highp float;
precision highp int;
#define SAMPLES $samples
"""

    private const val SKINNED_IN = """
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aBone;
layout(location=3) in vec2 aWeight;
layout(location=4) in vec4 aMarks;
uniform mat4 uBones[19];
mat4 skin(){ return uBones[int(aBone.x+.5)]*aWeight.x + uBones[int(aBone.y+.5)]*aWeight.y; }
"""

    fun handVertex() = head(0) + SKINNED_IN + """
uniform mat4 uViewProj;
uniform mat4 uCamMat;
out vec3 vPos; out vec3 vNormal; out vec3 vRest; out vec4 vMarks; out vec3 vCam;
void main(){
  mat4 m = skin();
  vec4 p = m*vec4(aPos,1.);
  // Ko'zgulangan (chap) qo'lda ham normal tashqariga qarashi uchun kofaktor matritsa.
  mat3 r = mat3(m);
  mat3 c = mat3(cross(r[1],r[2]),cross(r[2],r[0]),cross(r[0],r[1]));
  vNormal = normalize(c*aNormal)*sign(dot(r[0],c[0]));
  vPos = p.xyz; vRest = aPos; vMarks = aMarks;
  vec4 q = uCamMat*p; vCam = q.xyw;
  gl_Position = uViewProj*p;
}"""

    /** Yorug'lik, soya xaritasi va barmoq uchlari yaqinligidagi kontakt soyasi. */
    private const val LIGHTING = """
uniform vec3 uEye;
uniform vec3 uLightDir;
uniform vec3 uLightColor;
uniform vec3 uAmbient;
uniform vec3 uGlowPos;
uniform vec3 uGlowColor;
uniform vec4 uTips[$MAX_TIPS];
uniform int uTipCount;
uniform float uShadowPower;
#if SAMPLES > 0
uniform highp sampler2D uShadowMap;
uniform mat4 uShadowMat;
uniform float uShadowRange;
const vec2 DISC[16] = vec2[16](
 vec2(-.94,-.40),vec2(.95,-.77),vec2(-.09,-.93),vec2(.34,.29),vec2(-.92,.46),vec2(-.82,-.88),vec2(-.38,.28),vec2(.97,.76),
 vec2(.44,-.98),vec2(.54,-.47),vec2(-.26,-.42),vec2(.79,.19),vec2(-.24,1.),vec2(-.81,.91),vec2(.20,.79),vec2(.14,-.14));
#endif
float noise1(vec2 p){ return fract(52.9829189*fract(dot(p,vec2(.06711056,.00583715)))); }
/** x — yorug'lik ulushi. Soya to'suvchidan uzoqlashgan sari yumshoq va och bo'ladi. */
float shadow(vec3 p, vec3 n){
#if SAMPLES > 0
  vec4 q = uShadowMat*vec4(p+n*.0022,1.);
  vec3 s = q.xyz*.5+.5;
  vec2 m=min(s.xy,1.-s.xy); float side=smoothstep(.022,.07,min(m.x,m.y)); if(side<=0.||s.z>1.) return 1.;
  float a = noise1(gl_FragCoord.xy)*6.2832;
  mat2 rot = mat2(cos(a),sin(a),-sin(a),cos(a));
  float bias = .0012/uShadowRange + .0015/uShadowRange*(1.-abs(dot(n,uLightDir)));
  float sum=0., cnt=0.;
  for(int i=0;i<SAMPLES;i++){
    float d = texture(uShadowMap,s.xy+rot*DISC[i]*.022).r;
    if(d<s.z-bias){ sum+=s.z-d; cnt+=1.; }
  }
  if(cnt<.5) return 1.;
  float gap = sum/cnt*uShadowRange;
  float radius = clamp(gap*.11,.0016,.022);
  float lit=0.;
  for(int i=0;i<SAMPLES;i++) lit += step(s.z-bias,texture(uShadowMap,s.xy+rot*DISC[i]*radius).r);
  lit /= float(SAMPLES);
  return 1.-(1.-lit)*side*mix(1.,.35,smoothstep(.02,.35,gap));
#else
  return 1.;
#endif
}
float contact(vec3 p, vec3 n){
  float o=0.;
  for(int i=0;i<uTipCount;i++){
    vec3 d=uTips[i].xyz-p; float l=length(d); float r=uTips[i].w;
    o += max(0.,dot(n,d)/l)*pow(r/max(l,r),2.2);
  }
  return clamp(1.-o*.75,0.,1.);
}
vec3 glow(vec3 p, vec3 n, float wrap){
  vec3 d=uGlowPos-p; float l=length(d);
  return uGlowColor*clamp((dot(n,d/l)+wrap)/(1.+wrap),0.,1.)/(1.+l*l*14.);
}
float ggx(vec3 n, vec3 v, vec3 l, float rough, float f0){
  vec3 h=normalize(v+l); float nl=max(dot(n,l),0.), nv=max(dot(n,v),.05), nh=max(dot(n,h),0.), vh=max(dot(v,h),0.);
  float a=rough*rough, a2=a*a, d=nh*nh*(a2-1.)+1.;
  float k=a*.5+.06;
  return a2/(3.1416*d*d)*(f0+(1.-f0)*pow(1.-vh,5.))/(4.*(nl*(1.-k)+k)*(nv*(1.-k)+k))*nl;
}
vec3 tone(vec3 c){ c=c/(1.+c*.22); return pow(clamp(c,0.,1.),vec3(1./2.2)); }
"""

    fun handFragment(samples: Int) = head(samples) + LIGHTING + """
in vec3 vPos; in vec3 vNormal; in vec3 vRest; in vec4 vMarks; in vec3 vCam;
uniform vec3 uSkin;
uniform sampler2D uCam;
uniform float uReal;
uniform vec4 uChroma; // o'rtacha Cb, Cr va ularning tarqalishi
uniform float uGhost;
out vec4 outColor;
float hash(vec3 p){ p=fract(p*.3183099+.1); p*=17.; return fract(p.x*p.y*p.z*(p.x+p.y+p.z)); }
float vnoise(vec3 x){ vec3 i=floor(x),f=fract(x); f=f*f*(3.-2.*f);
  return mix(mix(mix(hash(i),hash(i+vec3(1,0,0)),f.x),mix(hash(i+vec3(0,1,0)),hash(i+vec3(1,1,0)),f.x),f.y),
             mix(mix(hash(i+vec3(0,0,1)),hash(i+vec3(1,0,1)),f.x),mix(hash(i+vec3(0,1,1)),hash(i+vec3(1,1,1)),f.x),f.y),f.z); }
float arc(vec2 p, vec2 c, float r, float w){ return exp(-pow((length(p-c)-r)/w,2.)); }
float relief(vec3 q){
  vec3 m=q*1000.;
  float h = vnoise(m*1.15)*.10 + vnoise(m*vec3(2.6,1.7,2.6))*.06;
  float back=1.-vMarks.y;
  float kn=smoothstep(.35,.9,vMarks.z);
  h -= kn*back*(.22*pow(.5+.5*sin(m.y*3.1+vnoise(m*.35)*3.),3.));
  float crease = kn*vMarks.y*pow(.5+.5*cos(m.y*1.5+vnoise(m*.3)*1.5),8.);
  vec2 p=m.xy;
  float lines = arc(p,vec2(-39.,38.),30.,1.1)*step(p.x,2.)*step(18.,p.y);
  lines = max(lines, arc(p,vec2(6.,112.),50.,1.1)*smoothstep(-26.,-20.,p.x)*(1.-smoothstep(22.,34.,p.x))*step(p.y,80.));
  lines = max(lines, arc(p,vec2(-8.,128.),56.,1.)*smoothstep(-16.,-6.,p.x)*step(p.y,84.)*step(p.x,36.));
  h -= (crease*.5 + lines*.75*vMarks.y);
  return h*(1.-vMarks.x);
}
void main(){
  vec3 n=normalize(vNormal), v=normalize(uEye-vPos);
  if(dot(n,v)<0. && !gl_FrontFacing) n=normalize(n+v*.2);
  // Teri relyefi: ekrandagi hosila orqali normal og'diriladi.
  float h=relief(vRest);
  vec3 dx=dFdx(vPos), dy=dFdy(vPos); float hx=dFdx(h), hy=dFdy(h);
  vec3 g=cross(dy,n)*hx+cross(n,dx)*hy; float det=dot(dx,cross(dy,n));
  vec3 bn=normalize(abs(det)*n-sign(det)*g*.00042);
  float nail=vMarks.x;
  vec3 base=uSkin;
  float luma=dot(uSkin,vec3(.3,.6,.1));
  base=mix(base,base*vec3(1.10,.94,.92)+vec3(.05,.015,.01)*luma,vMarks.y*.8);
  base*=mix(vec3(1.),vec3(1.06,.86,.82),clamp(vMarks.z*.55+vMarks.w*.35,0.,1.));
  base*=.94+.12*vnoise(vRest*260.);
  base*=1.+h*.22;
  vec3 nailColor=mix(uSkin,vec3(.80,.50,.44),.45)*1.12;
  base=mix(base,nailColor,nail);
  vec3 skinBase=base;
  // Haqiqiy kamera tasviri: faqat rangi shu qo'l terisiga mos piksellar olinadi, fon esa yo'q.
  float real=0.;
  if(uReal>0. && vCam.z>0.){
    vec2 uv=vCam.xy/vCam.z;
    if(uv.x>0.&&uv.x<1.&&uv.y>0.&&uv.y<1.){
      vec3 c=texture(uCam,uv).rgb;
      float y=dot(c,vec3(.299,.587,.114));
      vec2 ch=vec2((c.b-y)*.564,(c.r-y)*.713);
      float away=length((ch-uChroma.xy)/max(uChroma.zw,vec2(.012)));
      real=uReal*(1.-smoothstep(2.4,4.2,away))*smoothstep(.04,.12,y);
      base=mix(base,pow(c,vec3(2.2)),real);
    }
  }
  float lit=shadow(vPos,n)*1.;
  float ao=mix(1.,.72,(1.-smoothstep(-.6,.2,bn.y))*.5);
  vec3 l=uLightDir; float nl=dot(bn,l);
  // Teri ostida yorug'lik tarqalishi: soya chegarasi qizg'ish.
  vec3 wrap=clamp((nl+vec3(.42,.20,.14))/(1.+vec3(.42,.20,.14)),0.,1.);
  vec3 sub=mix(vec3(lit),vec3(sqrt(lit),lit,lit),.6);
  vec3 col=base*(uLightColor*wrap*sub+uAmbient*(.62+.38*bn.y)*ao+glow(vPos,bn,.3));
  // Kamera tasvirida haqiqiy yorug'lik allaqachon bor, shuning uchun unga faqat virtual soya qo'shiladi.
  vec3 already=base*(uAmbient+uLightColor*.8)*mix(.55,1.,lit)+base*glow(vPos,bn,.3);
  col=mix(col,already,real);
  float rough=mix(.47+.1*vnoise(vRest*900.),.2,nail);
  float f0=mix(.028,.045,nail);
  col+=(uLightColor*ggx(bn,v,l,rough,f0)*lit+uGlowColor*ggx(bn,v,normalize(uGlowPos-vPos),rough,f0)*.25)*(1.-real*.85);
  float rim=pow(1.-max(dot(n,v),0.),4.);
  col+=(uAmbient*.35+uGlowColor*.12)*rim*(1.-real);
  float a=smoothstep(-.050,-.012,vRest.y)*uGhost;
  if(a<.02) discard;
  outColor=vec4(tone(col)*a,a);
}"""

    fun shadowHandVertex() = head(0) + SKINNED_IN + "uniform mat4 uViewProj;\nvoid main(){ gl_Position=uViewProj*skin()*vec4(aPos,1.); }"
    fun shadowObjectVertex() = head(0) +
        "layout(location=0) in vec3 aPos;\nuniform mat4 uModel;\nuniform mat4 uViewProj;\nvoid main(){ gl_Position=uViewProj*uModel*vec4(aPos,1.); }"
    fun shadowFragment() = head(0) + "void main(){}"

    /** Oyna, pol va 3D jismlar uchun umumiy uch. */
    fun objectVertex() = head(0) + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;
uniform mat4 uModel; uniform mat4 uViewProj;
out vec3 vPos; out vec3 vNormal; out vec2 vUv;
void main(){
  vec4 p=uModel*vec4(aPos,1.); vPos=p.xyz; vUv=aUv;
  mat3 r=mat3(uModel);
  vNormal=normalize(mat3(cross(r[1],r[2]),cross(r[2],r[0]),cross(r[0],r[1]))*aNormal);
  gl_Position=uViewProj*p;
}"""

    /** Ko'p nusxali chizish: bir xil shakldagi yuzlab narsa bitta buyruq bilan chiziladi. */
    private const val INSTANCE = """
layout(location=3) in mat4 aModel; layout(location=7) in vec4 aColor; layout(location=8) in vec4 aLook; layout(location=9) in vec4 aCell;
uniform mat4 uViewProj;"""
    fun thingVertex() = head(0) + """
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
layout(location=2) in vec2 aUv;""" + INSTANCE + """
out vec3 vPos; out vec3 vNormal; out vec2 vUv; out vec4 vColor; out vec4 vLook; out vec4 vCell;
void main(){
  vec4 p=aModel*vec4(aPos,1.); vPos=p.xyz; vUv=aUv; vColor=aColor; vLook=aLook; vCell=aCell;
  mat3 r=mat3(aModel);
  vNormal=normalize(mat3(cross(r[1],r[2]),cross(r[2],r[0]),cross(r[0],r[1]))*aNormal);
  gl_Position=uViewProj*p;
}"""
    fun shadowThingVertex() = head(0) + "layout(location=0) in vec3 aPos;" + INSTANCE + "\nvoid main(){ gl_Position=uViewProj*aModel*vec4(aPos,1.); }"

    /**
     * Veb-oyna yuzasi: sahifaning o'zi pastdagi qatlamda, bu yerda faqat unga tushgan soya chiziladi
     * va chuqurlik yoziladi — orqadagi barmoq shu tufayli berkiladi.
     */
    fun windowFragment(samples: Int) = head(samples) + LIGHTING + """
in vec3 vPos; in vec3 vNormal; in vec2 vUv;
uniform vec2 uSize; uniform float uCorner; uniform vec4 uEdge;
out vec4 outColor;
void main(){
  vec2 q=abs(vUv-.5)*uSize-uSize*.5+uCorner;
  float d=length(max(q,0.))+min(max(q.x,q.y),0.)-uCorner;
  if(d>0.) discard;
  vec3 n=normalize(vNormal);
  float dark=(1.-shadow(vPos,n))*.55;
  dark=1.-(1.-dark)*mix(1.,contact(vPos,n),.8);
  dark*=uShadowPower;
  float e=smoothstep(-.0026,-.0008,d)*uEdge.a;
  outColor=vec4(uEdge.rgb*e,max(dark*(1.-e),e));
}"""

    /** Pol: ko'rinmas, faqat soya va mayin to'r. */
    fun floorFragment(samples: Int) = head(samples) + LIGHTING + """
in vec3 vPos; in vec3 vNormal; in vec2 vUv;
uniform float uGrid;
out vec4 outColor;
void main(){
  float dark=(1.-shadow(vPos,vec3(0,1,0)))*.5;
  dark=1.-(1.-dark)*contact(vPos,vec3(0,1,0));
  vec2 g=vPos.xz*10.; vec2 w=fwidth(g)*1.2; vec2 l=1.-smoothstep(vec2(0.),w,abs(fract(g-.5)-.5));
  float fade=1.-smoothstep(.2,1.1,length(vUv-.5)*2.);
  float line=max(l.x,l.y)*.16*fade*uGrid;
  float a=dark*fade*uShadowPower;
  outColor=vec4(vec3(.62,.72,.84)*line,max(a*(1.-line),line));
}"""

    fun objectFragment(samples: Int) = head(samples) + LIGHTING + """
in vec3 vPos; in vec3 vNormal; in vec2 vUv;
in vec4 vColor; in vec4 vLook; in vec4 vCell; uniform float uFog; uniform vec3 uFogColor;
#define uColor vColor
#define uMetal vLook.x
#define uRough vLook.y
#define uGlow vLook.z
#define uHighlight vLook.w
uniform sampler2D uTex; uniform float uHasTex; uniform float uFlat;
out vec4 outColor;
void main(){
  // Oyna va orqa kamera tasviri: tayyor rasm, yorug'lik qayta hisoblanmaydi.
  if(uFlat>.5){ outColor=vec4(texture(uTex,vUv).rgb*uColor.rgb*.96,1.); return; }
  vec3 v=normalize(uEye-vPos), n=normalize(vNormal); if(dot(n,v)<0.) n=-n;
  // Yozuv va belgilar: umumiy rasmdan bitta katak olinadi.
  if(vCell.w>.5){ vec4 t=texture(uTex,vCell.xy+vUv*vCell.z); vec3 k=vCell.w>1.5?pow(t.rgb/max(t.a,.01),vec3(2.2))*uColor.rgb:uColor.rgb; float a=t.a*uColor.a; if(a<.04) discard; k=k*(.55+.45*max(dot(n,uLightDir),0.))*(1.+uGlow); outColor=vec4(tone(k)*a,a); return; }
  vec4 c=uColor; if(uHasTex>.5){ vec4 t=texture(uTex,vUv); c*=vec4(pow(t.rgb,vec3(2.2)),t.a); }
  if(c.a<.02) discard;
  float lit=shadow(vPos,n), ao=contact(vPos,n);
  vec3 l=uLightDir; float nl=max(dot(n,l),0.);
  vec3 col=c.rgb*(1.-uMetal*.85)*(uLightColor*nl*lit+uAmbient*(.6+.4*n.y)*ao+glow(vPos,n,.1));
  vec3 spec=mix(vec3(1.),c.rgb*2.,uMetal);
  col+=spec*uLightColor*ggx(n,v,l,uRough,mix(.04,.6,uMetal))*lit;
  vec3 r=reflect(-v,n); float sky=smoothstep(-.4,.9,r.y);
  col+=spec*uAmbient*sky*mix(.10,.9,uMetal)*(1.-uRough*.7)*ao;
  col+=vec3(1.,.46,.09)*uHighlight*(.10+.6*pow(1.-max(dot(n,v),0.),2.5));
  col+=c.rgb*uGlow;
  // Yo'lda uzoqdagi narsa havo rangiga singadi.
  if(uFog>0.) col=mix(col,uFogColor,uFog*(1.-exp(-max(0.,length(uEye-vPos)-12.)*.009)));
  outColor=vec4(tone(col)*c.a,c.a);
}"""

    /** Tegish nuqtasi va ko'rsatkich halqasi; bosim oshgani sari halqa torayadi. */
    fun markerFragment() = head(0) + """
in vec3 vPos; in vec3 vNormal; in vec2 vUv;
uniform vec4 uColor; uniform float uPress;
out vec4 outColor;
void main(){
  float r=length(vUv-.5)*2.; float w=fwidth(r);
  float ring=mix(.86,.36,uPress);
  float a=(1.-smoothstep(-w,w,abs(r-ring)-.07))*(1.-uPress*.3)+(1.-smoothstep(.30-w,.30+w,r))*uPress;
  a=clamp(a,0.,1.)*uColor.a;
  if(a<.01) discard;
  outColor=vec4(uColor.rgb*a,a);
}"""

    /** ARCore kamera tasviri (tashqi tekstura). */
    const val CAMERA_VERTEX = """#version 300 es
layout(location=0) in vec2 aPos; layout(location=1) in vec2 aUv; out vec2 vUv;
void main(){ vUv=aUv; gl_Position=vec4(aPos,0.,1.); }"""
    const val CAMERA_FRAGMENT = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uTex; in vec2 vUv; out vec4 outColor;
void main(){ outColor=vec4(texture(uTex,vUv).rgb,1.); }"""

    const val ENV_VERTEX = """#version 300 es
layout(location=0) in vec2 aPos; out vec2 vP;
void main(){ vP=aPos; gl_Position=vec4(aPos,0.,1.); }"""

    /**
     * Virtual muhit: har piksel uchun nur hisoblanadi, shuning uchun bosh qimirlaganda chuqurlik haqiqiydek siljiydi.
     * uPlace: 0 xona, 1 tog' ayvoni, 2 tungi shahar, 3 koinot, 4 yo'l, 5 bouling zali, 6 sport zali.
     */
    const val ENV_FRAGMENT = """#version 300 es
precision highp float;
in vec2 vP; out vec4 outColor;
uniform vec3 uEye; uniform vec3 uX; uniform vec3 uY; uniform vec3 uZ;
uniform int uPlace; uniform float uTable; uniform float uHasTable; uniform float uTime; uniform vec3 uTint; uniform float uDetail;
float h1(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y); }
float n2(vec2 x){ vec2 i=floor(x),f=fract(x); f=f*f*(3.-2.*f); return mix(mix(h1(i),h1(i+vec2(1,0)),f.x),mix(h1(i+vec2(0,1)),h1(i+vec2(1,1)),f.x),f.y); }
float fbm(vec2 p){ float a=n2(p)*.5+n2(p*2.1+7.)*.27; if(uDetail>.5) a+=n2(p*4.3+3.)*.14+n2(p*8.7)*.07; else a+=.1; return a; }
vec3 wood(vec2 p, vec3 a, vec3 b, float fade){
  float g=n2(vec2(p.x*2.2,p.y*34.))*.55+n2(vec2(p.x*9.,p.y*150.))*.30*fade; float r=n2(vec2(p.x*1.1,p.y*5.+n2(p*1.6)*2.5));
  return mix(a,b,clamp(g*.75+r*.5-.12,0.,1.));
}
vec3 planks(vec2 p, vec3 a, vec3 b, float w, float l, float fade){
  float row=floor(p.y/w); float off=h1(vec2(row,3.))*l; float col=floor((p.x+off)/l); float id=h1(vec2(row,col));
  vec3 c=wood(p+vec2(id*37.,id*11.),a,b,fade)*(.82+.36*id);
  vec2 q=vec2(fract((p.x+off)/l)*l,fract(p.y/w)*w); float e=min(min(q.x,l-q.x),min(q.y,w-q.y)); return c*mix(1.,smoothstep(0.,.004,e)*.5+.5,fade);
}
vec3 skyDay(vec3 d){
  float y=max(d.y,0.); vec3 c=mix(vec3(.72,.82,.92),vec3(.17,.38,.74),pow(y,.55));
  vec3 s=normalize(vec3(-.45,.42,-.79)); float k=max(dot(d,s),0.); c+=vec3(1.,.82,.55)*(pow(k,260.)*3.+pow(k,9.)*.16);
  if(d.y>.02){ vec2 q=d.xz/(d.y+.12)*1.15+uTime*.004; float m=smoothstep(.50,.86,fbm(q)); c=mix(c,vec3(.98,.97,.95)*(.82+.25*fbm(q*2.+4.)),m*.8*smoothstep(.02,.16,d.y)); }
  return c;
}
float ridge(float a, float s, float f){ return (n2(vec2(a*f,s))*.6+n2(vec2(a*f*2.3,s+4.))*.28+n2(vec2(a*f*5.1,s+9.))*.12); }
vec3 nature(vec3 d){
  float a=atan(d.x,-d.z); vec3 c=skyDay(d);
  float m1=ridge(a,1.,2.2)*.30+.03, m2=ridge(a,5.,3.1)*.17+.005, m3=ridge(a,8.,5.)*.085-.02; float y=d.y;
  if(y<m1){ float sn=smoothstep(.17,.23,y+n2(vec2(a*30.,y*40.))*.05); c=mix(vec3(.30,.38,.50),vec3(.88,.92,.97),sn); c=mix(c,vec3(.60,.71,.83),.42); }
  if(y<m2) c=mix(vec3(.12,.22,.20),vec3(.45,.58,.66),.45);
  if(y<m3) c=vec3(.085,.17,.09)*(.75+.5*n2(vec2(a*90.,y*120.)));
  if(y<-.035){ float t=-1.2/y; vec2 p=d.xz*t; vec3 r=normalize(vec3(d.x,abs(d.y)+.02+.02*n2(p*1.5+uTime*.12),d.z)); vec3 w=mix(vec3(.04,.15,.20),skyDay(r),.45); c=mix(w,vec3(.45,.58,.66),smoothstep(30.,160.,t)); c+=.10*pow(n2(p*vec2(1.,3.)+uTime*.2),6.); }
  return c;
}
vec3 city(vec3 d){
  float a=atan(d.x,-d.z); vec3 c=mix(vec3(.10,.07,.14),vec3(.008,.012,.035),smoothstep(0.,.5,d.y))+vec3(.16,.07,.05)*exp(-max(d.y,0.)*9.);
  if(d.y>.05){ vec2 q=vec2(a*70.,d.y*80.); float s=h1(floor(q)); c+=step(.988,s)*(1.-smoothstep(0.,.22,length(fract(q)-.5)))*.6; }
  for(int k=2;k>=0;k--){ float f=9.+float(k)*7.; float id=floor(a*f); float hh=(.05+.27*h1(vec2(id,float(k)+2.)))*(1.-float(k)*.18); 
    if(d.y<hh&&d.y>-.5){ vec3 b=vec3(.018,.022,.04)*(1.+float(k)*.9); vec2 w=vec2(fract(a*f)*7.,(d.y+1.)*90./(1.+float(k)*.2)); vec2 iw=floor(w); vec2 fw=fract(w); float on=step(.52,h1(iw+id*13.+float(k)*57.)); 
      float lit=on*step(.2,fw.x)*step(fw.x,.8)*step(.25,fw.y)*step(fw.y,.75)*step(.5,w.x)*step(w.x,6.5); b+=mix(vec3(1.,.68,.32),vec3(.5,.72,1.),step(.8,h1(iw*1.7+id)))*lit*(.55-.13*float(k)); c=b; } }
  return c;
}
vec3 space(vec3 d){
  vec3 c=vec3(.004,.006,.016); float n=fbm(d.xy*2.3+d.z*1.7+3.); c+=vec3(.16,.05,.22)*pow(n,3.)*1.6+vec3(.02,.10,.20)*pow(fbm(d.yz*2.+9.),3.)*1.8;
  for(int k=0;k<2;k++){ float s=60.+float(k)*70.; vec3 q=d*s; vec3 i=floor(q); float r=h1(i.xy+i.z*7.3); float l=length(fract(q)-.5); c+=step(.985,r)*(1.-smoothstep(0.,.35,l))*(.6+.4*sin(uTime+r*90.)); }
  vec3 p=normalize(vec3(.62,.30,-.75)); float k=dot(d,p); if(k>.93){ float r=sqrt(max(1.-(1.-k)/.07,0.)); vec3 b=vec3(.10,.28,.55)+.5*vec3(.5,.6,.6)*smoothstep(.45,.7,fbm(d.xy*14.)); c=b*(.12+1.1*clamp(r*.8-(d.x-p.x)*3.2+.1,0.,1.)); } c+=vec3(.12,.3,.6)*pow(max(k,0.),46.)*.35;
  return c;
}
vec3 outside(vec3 d){ return uPlace==2?city(d):uPlace==3?space(d):nature(d); }
void main(){
  vec3 d=normalize(uX*vP.x+uY*vP.y+uZ); vec3 o=uEye; vec3 col; float table=uTable;
  if(uPlace==4){ // yo'l: osmon va ufq
    float a=atan(d.x,-d.z); col=skyDay(d); float m=ridge(a,2.,2.6)*.13-.01; if(d.y<m) col=mix(vec3(.16,.27,.18),vec3(.62,.72,.80),.5); if(d.y<-.005) col=mix(vec3(.24,.36,.14),vec3(.62,.72,.80),exp(d.y*16.)*.8);
    outColor=vec4(pow(clamp(col,0.,1.),vec3(1./2.2)),1.); return; }
  if(uPlace>=7){ // ochiq osmon: o'yin dunyolari
    float a=atan(d.x,-d.z); vec3 hz=uTint;
    if(uPlace==7){ col=skyDay(d); float m=ridge(a,2.,2.6)*.15-.01; if(d.y<m) col=mix(hz*.55,hz,.45); }
    else if(uPlace==8) col=d.y>-.05?city(vec3(d.x,max(d.y,0.),d.z))*1.6:hz;
    else if(uPlace==9) col=space(d)*1.5;
    else if(uPlace==10){ float y=clamp(d.y,0.,1.); col=mix(hz*1.5,vec3(.06,.05,.14),pow(y,.45)); vec3 s=normalize(vec3(-.35,.10,-.93)); float k=max(dot(d,s),0.); col+=vec3(1.5,.62,.22)*(pow(k,700.)*3.+pow(k,9.)*.45); col+=vec3(.8,.35,.22)*smoothstep(.45,.8,fbm(vec2(a*2.6,d.y*11.)))*(1.-y)*.5; float m=ridge(a,3.,3.1)*.17-.01; if(d.y<m) col=mix(vec3(.05,.03,.06),hz,.35); }
    else if(uPlace==11){ float y=d.y*.5+.5; col=hz*(.12+.55*pow(max(1.-abs(d.y),0.),3.))*(.7+.6*fbm(vec2(a*3.,d.y*4.))); }
    else { float y=clamp(d.y,0.,1.); col=mix(vec3(1.,.80,.72),vec3(.30,.55,.95),pow(y,.5)); col=mix(col,vec3(1.),smoothstep(.5,.75,fbm(vec2(a*2.,d.y*6.+1.)))*.7*smoothstep(0.,.15,d.y)); }
    if(d.y<0.) col=mix(hz*.8,col,uPlace==9||uPlace==11?1.:exp(d.y*14.));
    outColor=vec4(pow(clamp(col,0.,1.),vec3(1./2.2))+(h1(gl_FragCoord.xy)-.5)/255.,1.); return; }
  bool hall=uPlace>=5; float fl=table-(uPlace==5?.045:uPlace==6?0.:.74);
  vec3 lo=hall?vec3(-2.4,fl,-4.6):vec3(-2.3,fl,-3.0), hi=hall?vec3(2.4,fl+2.5,2.2):vec3(2.3,fl+2.6,2.2);
  vec3 t3=(mix(lo,hi,step(0.,d))-o)/(d+vec3(equal(d,vec3(0.)))*1e-5); float t=min(min(t3.x,t3.y),t3.z); vec3 p=o+d*t; vec3 sun=normalize(vec3(-.45,.75,.65));
  float fade=1./(1.+t*t*.5); vec3 warm=uPlace==2?vec3(.50,.36,.26):uPlace==3?vec3(.30,.36,.50):vec3(1.,.95,.88);
  if(t==t3.y){
    if(d.y<0.){
      if(uPlace==6){ col=planks(p.xz,vec3(.50,.28,.11),vec3(.66,.42,.20),.07,.9,fade); vec2 q=abs(p.xz-vec2(0.,-.75)); float ln=min(abs(q.x-.62),min(abs(length(p.xz-vec2(0.,-.35))-.55),abs(p.z+.35))); if(abs(p.x)<.63) col=mix(vec3(.85),col,smoothstep(.010,.016,ln)); }
      else if(uPlace==5) col=planks(p.zx,vec3(.16,.09,.05),vec3(.28,.17,.09),.12,1.2,fade);
      else { col=planks(p.xz,vec3(.23,.12,.06),vec3(.42,.25,.13),.11,1.1,fade); vec2 r=p.xz-vec2(0.,-1.1); float k=length(max(abs(r)-vec2(1.15,.72),0.)); if(k<.02){ float w=sin(r.x*52.)*sin(r.y*52.)*.5+.5; vec3 rug=mix(vec3(.27,.06,.045),vec3(.44,.15,.08),w*fade); float b=max(abs(r.x)/1.15,abs(r.y)/.72); rug=mix(rug,vec3(.62,.46,.24),(1.-smoothstep(.0,.015,abs(b-.86)))); rug=mix(rug,vec3(.05,.10,.20),step(.89,b)*.8); float dm=abs(fract(r.x*2.2)-.5)+abs(fract(r.y*2.2+.25)-.5); rug=mix(rug,vec3(.62,.46,.24),(1.-smoothstep(.0,.03,abs(dm-.33)))*fade*step(b,.84)); col=rug; } 
        // Derazadan tushgan yorug'lik dog'i.
        if(uPlace==0){ vec3 s=normalize(vec3(-.35,.62,-.70)); float u=(-2.98-p.z)/s.z; vec3 w=p+s*u; float in1=step(abs(abs(w.x)-.62),.50)*step(fl+.75,w.y)*step(w.y,fl+2.2); col*=1.+in1*1.6; } }
      float rf=pow(1.-max(-d.y,0.),3.); vec3 r=vec3(d.x,-d.y,d.z); if(!hall) col+=outside(normalize(r+vec3(0.,.1,0.)))*rf*.16*step(r.z,-.2)*step(abs(p.x+r.x*(-3.-p.z)/min(r.z,-.1)),1.4); else col+=vec3(.5,.5,.55)*rf*.12*(.5+.5*sin(p.x*5.2));
    } else { col=hall?vec3(.06,.065,.08):vec3(.80,.77,.72); if(hall){ vec2 q=abs(fract(vec2(p.x*.62+.5,p.z*.42))-.5); col+=(1.-smoothstep(.26,.30,q.x))*(1.-smoothstep(.09,.12,q.y))*(uPlace==5?vec3(.30,.45,1.4)*.8:vec3(1.6)); } else { vec2 q=abs(p.xz-vec2(0.,-.6)); float b=max(q.x-.9,q.y-.6); col+=warm*.9*(1.-smoothstep(0.,.03,abs(b))); } }
  } else if(t==t3.z&&d.z<0.){ // old devor
    if(uPlace==6){ col=mix(vec3(.07,.16,.36),vec3(.62,.64,.66),step(fl+.95,p.y)); col*=.9+.1*step(.02,abs(fract(p.x*1.25)-.5)); }
    else if(uPlace==5){ col=vec3(.035,.03,.06); float w=sin(p.x*3.1+uTime*.3)*.16+fl+1.25; col+=vec3(.95,.14,.45)*exp(-abs(p.y-w)*26.)+vec3(.10,.42,1.1)*exp(-abs(p.y-w-.22)*26.)+vec3(.05,.10,.3)*exp(-abs(p.y-w)*3.); }
    else { vec2 q=vec2(abs(p.x),p.y-fl); float wx=abs(q.x-.62); bool open=uPlace==3||uPlace==2||uPlace==1; vec2 hw=open?vec2(1.95,1.05):vec2(.53,.75); vec2 c0=open?vec2(0.,1.35):vec2(.62,1.48); vec2 g=abs(vec2(open?p.x:q.x,q.y)-c0)-hw; float e=max(g.x,g.y);
      if(e<-.035){ float bar=open?min(abs(abs(p.x)-.65),9.):min(abs(wx),abs(q.y-1.60)); if(bar<.014) col=(uPlace>=2?vec3(.10,.11,.13):vec3(.80,.78,.74)*.8); else col=outside(normalize(p-vec3(0.,fl+1.1,1.2))); }
      else if(e<.03) col=(uPlace==0?vec3(.86,.84,.80):vec3(.05,.055,.065))*(.75+.25*smoothstep(-.035,.03,e));
      else { col=(uPlace==0?vec3(.46,.53,.50):vec3(.09,.10,.13))*(.94+.08*n2(p.xy*38.)); if(uPlace==0&&q.y<.72){ float pn=abs(fract(p.x*1.7)-.5); col=vec3(.80,.78,.73)*(.86+.14*smoothstep(.40,.43,max(pn,abs(q.y-.38)*1.15))); } } } }
  else { float s=sign(p.x); col=hall?vec3(.10,.11,.15):(uPlace==0?vec3(.48,.54,.51):vec3(.08,.09,.12)); float u=t==t3.x?p.z:p.x, y=p.y-fl; col*=.95+.07*n2(vec2(u,y)*38.);
    if(hall){ if(uPlace==6) col=mix(vec3(.07,.16,.36),vec3(.60,.62,.64),step(.95,y)); else col+=vec3(.06,.22,.7)*exp(-abs(y-.5)*22.); }
    else { if(uPlace==0&&y<.72) col=vec3(.80,.78,.73)*(.86+.14*smoothstep(.40,.43,max(abs(fract(u*1.7)-.5),abs(y-.38)*1.15)));
      if(t==t3.x&&s>0.){ vec2 q=vec2(u+.9,y-1.35); if(abs(q.x)<.62&&abs(q.y)<.62){ vec2 c=vec2(q.x+.62,q.y+.62)/vec2(.31,.31); vec2 i=floor(c),f=fract(c); col=vec3(.20,.11,.055)*.8; if(f.y>.08&&f.x>.04&&f.x<.96){ float b=floor(f.x*9.); float r=h1(i*7.+b); float hh=.55+.35*r; col=f.y<hh+.08?.55*(.4+.6*vec3(h1(vec2(r,1.)),h1(vec2(r,2.))*.8,h1(vec2(r,3.))*.75)):vec3(.06,.035,.02); col*=.75+.25*step(.12,fract(f.x*9.)); } } }
      if(t==t3.x&&s<0.){ vec2 q=abs(vec2(u+1.0,y-1.5)); float e=max(q.x-.55,q.y-.38); if(e<0.){ vec2 w=vec2(u+1.,y-1.5); col=mix(vec3(.75,.42,.18),vec3(.10,.22,.34),smoothstep(-.3,.3,w.y+.16*sin(w.x*5.+1.))); col=mix(col,vec3(.90,.72,.40),(1.-smoothstep(.12,.13,length(w-vec2(.18,.10))))); } else if(e<.035) col=vec3(.14,.08,.04); } } }
  // Yumshoq umumiy yorug'lik: burchaklar qorong'iroq, deraza tomoni yorug'roq.
  if(!(t==t3.z&&d.z<0.&&!hall)||true){ vec3 a=min(p-lo,hi-p); float ao=1.; ao*=.62+.38*smoothstep(0.,.55,max(min(a.x,a.y),min(max(a.x,a.y),a.z))); float near=1.35/(1.+.16*dot(p-vec3(0.,fl+1.4,-2.4),p-vec3(0.,fl+1.4,-2.4))); bool glass=t==t3.z&&d.z<0.&&!hall; if(!glass) col*=ao*(hall?(uPlace==5?.75:.95):near)*(hall?vec3(1.):warm); }
  // Stol.
  if(uHasTable>.5&&uPlace<4&&d.y<0.){ float k=(table-o.y)/d.y; vec3 q=o+d*k; vec2 b=abs(q.xz-vec2(0.,-.20))-vec2(.66,.46); float e=length(max(b+.05,0.))-.05;
    if(k>0.&&e<0.){ vec3 w=wood(q.xz*vec2(1.6,1.)+4.,uPlace==3?vec3(.10,.11,.13):vec3(.20,.095,.04),uPlace==3?vec3(.17,.18,.21):vec3(.40,.22,.105),1.); vec3 r=reflect(d,vec3(0.,1.,0.)); float f=.03+.75*pow(1.-max(-d.y,0.),4.); float rz=(-3.-q.z)/min(r.z,-.05); vec3 rp=q+r*rz; float inw=r.z<0.&&abs(rp.x)<1.2&&rp.y<fl+2.2&&rp.y>fl+.7?1.:.18;
      col=w*(.85+.35*(1.-smoothstep(-.7,.6,q.z)))*warm*1.15+outside(normalize(r))*f*inw*.8; col*=.75+.25*(1.-smoothstep(-.02,0.,e)); }
    else { float k2=(table-.035-o.y)/d.y; vec3 q2=o+d*k2; vec2 b2=abs(q2.xz-vec2(0.,-.20))-vec2(.66,.46); if(k2>0.&&length(max(b2+.05,0.))-.05<0.) col=vec3(.13,.06,.028)*warm; } }
  col*=uTint; col=col/(1.+col*.22);
  outColor=vec4(pow(clamp(col,0.,1.),vec3(1./2.2))+(h1(gl_FragCoord.xy)-.5)/255.,1.);
}"""
}
