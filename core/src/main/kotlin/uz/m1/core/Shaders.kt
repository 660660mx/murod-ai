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
  if(s.x<0.||s.y<0.||s.x>1.||s.y>1.||s.z>1.) return 1.;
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
  return 1.-(1.-lit)*mix(1.,.35,smoothstep(.02,.35,gap));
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
uniform vec4 uColor; uniform float uMetal; uniform float uRough; uniform float uHighlight;
uniform sampler2D uTex; uniform float uHasTex;
out vec4 outColor;
void main(){
  vec3 v=normalize(uEye-vPos), n=normalize(vNormal); if(dot(n,v)<0.) n=-n;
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
}
