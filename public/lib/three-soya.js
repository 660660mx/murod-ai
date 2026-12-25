// three-soya.js: sun shadows that behave like real ones in Three.js. Sharp where the object touches the ground, soft far away from it.
// Reason: the sun is a disc 0.53 degrees wide, so the edge blurs by 9.3 mm for every metre between the object and its shadow.
//   soyaniYoq(renderer) once before the first render; soyaMosla(light, muhit) whenever sun, weather or shadow camera change.
import * as T from "three";
export function soyaniYoq(renderer, { qidiruv = 12, namuna = 28 } = {}) {
  renderer.shadowMap.enabled = true; renderer.shadowMap.type = T.BasicShadowMap; const C = T.ShaderChunk, src = C.shadowmap_pars_fragment, a = src.lastIndexOf("float getShadow( sampler2D shadowMap"); /* the last one belongs to the basic type, an earlier one to VSM */ if (a < 0) { console.warn("three-soya: this Three.js version has another shadow function, ordinary soft shadows are used"); renderer.shadowMap.type = T.PCFShadowMap; return false; }
  let d = 0, b = src.indexOf("{", a); for (let i = b; i < src.length; i++) { if (src[i] === "{") d++; else if (src[i] === "}" && --d === 0) { b = i + 1; break; } }
  C.shadowmap_pars_fragment = src.slice(0, a) + `float soyaShov(vec2 p){ return fract(52.9829189*fract(dot(p,vec2(.06711056,.00583715)))); }
  vec2 soyaNuqta(int i,float n,float f){ float r=sqrt((float(i)+.5)/n),t=float(i)*2.399963+f; return vec2(cos(t),sin(t))*r; }
  float getShadow( sampler2D shadowMap, vec2 shadowMapSize, float shadowIntensity, float shadowBias, float shadowRadius, vec4 shadowCoord ) {
    vec3 s=shadowCoord.xyz/shadowCoord.w; vec3 X=dFdx(s),Y=dFdy(s); if(any(lessThan(s.xy,vec2(.002)))||any(greaterThan(s.xy,vec2(.998)))||s.z>1.) return 1.;
    float J=X.x*Y.y-X.y*Y.x; vec2 g=abs(J)>1e-14?vec2(Y.y*X.z-X.y*Y.z,X.x*Y.z-Y.x*X.z)/J:vec2(0.); g=clamp(g,-3.,3.); // slope of the receiving surface, so wide filters do not shade the surface with itself
    float tx=1./shadowMapSize.x,f=soyaShov(gl_FragCoord.xy)*6.2832,zr=s.z+shadowBias,zb=0.,n=0.,R=clamp(shadowRadius*zr*.35,tx*2.,tx*40.);
    for(int i=0;i<${qidiruv};i++){ vec2 o=soyaNuqta(i,${qidiruv}.,f)*R; float z=textureLod(shadowMap,s.xy+o,0.).r; if(z<zr+clamp(dot(g,o),-tx*.7,0.)-tx*.15){ zb+=z; n+=1.; } } if(n<.5){ if(textureLod(shadowMap,s.xy,0.).r>=zr-tx*.15) return 1.; zb=zr; n=1.; } /* nothing found around, but the point itself is covered: a thin object, keep it sharp */
    float P=clamp((zr-zb/n)*shadowRadius*.5,tx*1.8,tx*48.),q=0.; for(int i=0;i<${namuna};i++){ vec2 o=soyaNuqta(i,${namuna}.,f)*P; vec2 uv=(s.xy+o)*shadowMapSize-.5,w=fract(uv); ivec2 k=ivec2(floor(uv)); float r=zr+clamp(dot(g,o),-tx*.7,0.)-tx*.15;
      vec4 z=vec4(texelFetch(shadowMap,k,0).r,texelFetch(shadowMap,k+ivec2(1,0),0).r,texelFetch(shadowMap,k+ivec2(0,1),0).r,texelFetch(shadowMap,k+ivec2(1,1),0).r); vec4 l=step(vec4(r),z); q+=mix(mix(l.x,l.y,w.x),mix(l.z,l.w,w.x),w.y); }
    return mix(1.,q/${namuna}.,shadowIntensity); }` + src.slice(b); return true;
}
/** Puts the light where the sun is and sets the width of the soft edge. markaz: what the player looks at, R: half size of the shadowed area in metres. */
export function soyaMosla(light, m, markaz = [0, 0, 0], R = 14) {
  const q = m.quyosh, d = 60, c = light.shadow.camera, S = light.shadow.mapSize.x, tx = (2 * R) / S; if (c.right !== R) { c.left = c.bottom = -R; c.right = c.top = R; c.near = 1; c.far = 120; c.updateProjectionMatrix(); } const y = q.yon, v = new T.Vector3(...y), r = new T.Vector3(0, 1, 0).cross(v).normalize(), u = v.clone().cross(r), k = new T.Vector3(...markaz), a = Math.round(k.dot(r) / tx) * tx, b = Math.round(k.dot(u) / tx) * tx; k.copy(r).multiplyScalar(a).addScaledVector(u, b).addScaledVector(v, new T.Vector3(...markaz).dot(v)); /* whole texels only, or edges crawl */ light.target.position.copy(k); light.target.updateMatrixWorld(); light.position.copy(k).addScaledVector(v, d);
  light.shadow.radius = ((c.far - c.near) * q.yarimSoya) / (2 * R); light.shadow.normalBias = Math.max(tx * 1.8, .007); light.shadow.bias = -tx * .02; light.castShadow = q.lyuks > 200;
}
