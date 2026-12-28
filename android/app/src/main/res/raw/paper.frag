#version 300 es
precision highp float;
// 활판으로 누른 종이 한 장. uPress: R=잉크 자국(또렷함) G=눌린 깊이(부드러움) B=맨 누름(잉크 없음)
uniform sampler2D uPress;
uniform vec2 uSize;      // 화면 픽셀
uniform vec2 uLight;     // 빛의 자리, 0..1 (왼쪽 위가 0,0)
uniform float uHeight;   // 빛의 높이. 낮을수록 요철이 길게 드러난다
uniform float uOpen;     // 0 어둠 → 1 다 밝음
uniform float uLamp;     // 0 창으로 드는 햇빛 → 1 밤의 등불
uniform float uDpi;      // 1dp 의 픽셀 수
uniform vec3 uPaper;
uniform vec3 uInk;
uniform vec3 uSun;
uniform vec3 uShade;
in vec2 vUv;
out vec4 outColor;

float hash(vec2 p){ p=fract(p*vec2(123.34,456.21)); p+=dot(p,p+45.32); return fract(p.x*p.y); }
float noise(vec2 p){
  vec2 i=floor(p), f=fract(p); f=f*f*(3.0-2.0*f);
  return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
}
// 솜 섞인 종이: 굵은 구름 + 여러 방향으로 누운 섬유
float fibre(vec2 p){
  float h=noise(p*0.16)*0.9+noise(p*0.55)*0.55+noise(p*1.5)*0.3;
  for(int i=0;i<3;i++){
    float a=float(i)*1.07+0.4; mat2 r=mat2(cos(a),-sin(a),sin(a),cos(a));
    vec2 q=r*p; h+=(1.0-abs(noise(vec2(q.x*0.11,q.y*0.9)+float(i)*17.0)*2.0-1.0))*0.22;
  }
  return h;
}
float relief(vec2 px){
  vec4 t=texture(uPress,px/uSize);
  float deep=max(t.g,t.b);
  return fibre(px/uDpi)*0.13*(1.0-deep*0.75)-deep*3.0;
}
// 십자 창살이 드리운 그림자
float window(vec2 p){
  vec2 q=p-vec2(uLight.x*0.35-0.10,uLight.y*0.30-0.04);
  q.x+=q.y*(0.42-uLight.x*0.55);
  float s=0.012+0.030*q.y;
  vec2 c=vec2(0.30,0.40), g=abs(fract(q/c+0.5)-0.5)*c;
  float bar=smoothstep(0.010-s*0.4,0.010+s,min(g.x,g.y));
  vec2 e=smoothstep(vec2(-0.02)-s,vec2(-0.02)+s,q)*(1.0-smoothstep(vec2(0.92,1.24)-s*2.0,vec2(0.92,1.24)+s*2.0,q));
  return bar*e.x*e.y;
}
void main(){
  vec2 px=vUv*uSize; float asp=uSize.y/uSize.x;
  vec2 p=vec2(vUv.x,vUv.y*asp), l=vec2(uLight.x,uLight.y*asp);
  float e=max(1.0,uDpi*0.42);
  float h=relief(px);
  vec2 g=vec2(relief(px+vec2(e,0))-h,relief(px+vec2(0,e))-h)/(e/uDpi);
  vec3 n=normalize(vec3(-g*0.42,1.0));
  vec3 toL=vec3(l-p,uHeight); float d=length(toL.xy); vec3 L=normalize(toL);
  float flat_=L.z, dif=max(dot(n,L),0.0);
  float edge=dif/max(flat_,0.12);                 // 평평한 종이를 1로 둔 요철
  edge=clamp(edge,0.25,1.75);
  // 눌린 벽이 바닥에 드리우는 짧은 그림자
  vec2 dir=normalize(l-p+1e-4); float sh=0.0;
  for(int i=1;i<=4;i++){ float k=float(i)*uDpi*0.55; float r=relief(px+dir*k); sh=max(sh,(r-h)/3.0-float(i)*0.14*uHeight*2.0); }
  sh=clamp(sh,0.0,1.0);
  vec4 t=texture(uPress,vUv);
  float pool=exp(-d*d*mix(0.55,1.25,uLamp));
  float win=mix(window(p),1.0,uLamp);
  float lit=mix(0.30+0.70*win,0.20+0.95*pool,uLamp)*mix(1.0,0.72+0.36*pool,1.0-uLamp);
  // 처음 열 때 빛이 한쪽에서 번져 든다
  float front=smoothstep(uOpen*2.9-0.75,uOpen*2.9-1.45+0.0001,d);
  lit*=mix(front,1.0,smoothstep(0.85,1.0,uOpen));
  vec3 paper=uPaper*(0.975+0.05*fibre(px/uDpi*0.7)/2.0);
  float speck=smoothstep(0.982,1.0,noise(px/uDpi*0.9+31.0)); paper*=1.0-speck*0.16;
  // 잉크는 종이결 때문에 고르게 앉지 않는다
  float salt=smoothstep(0.62,0.98,noise(px/uDpi*2.3))*0.20;
  float ink=t.r*(0.95-salt);
  vec3 base=mix(paper,uInk,ink);
  vec3 light=mix(uShade,uSun,clamp(lit,0.0,1.1));
  vec3 c=base*light*mix(1.0,edge,0.30+0.65*clamp(lit,0.0,1.0))*(1.0-sh*0.34);
  // 젖은 듯한 잉크의 윤
  float spec=pow(max(dot(n,normalize(L+vec3(0,0,1))),0.0),38.0);
  c+=uSun*spec*t.r*0.075*lit;
  c+=(hash(px)-0.5)/160.0;
  outColor=vec4(c,1.0);
}
