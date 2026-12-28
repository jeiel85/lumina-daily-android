#version 300 es
precision highp float;
// 종이결. 빛과 상관없이 늘 같으므로 화면 크기가 정해질 때 한 번만 굽고 paper.frag 가 읽는다.
// R=섬유의 높이 G=종이 빛깔의 얼룩 B=티끌 A=잉크가 덜 앉은 자리
uniform vec2 uSize;
uniform float uDpi;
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
void main(){
  // 텍스처는 아래줄이 0 이라, 읽을 때 화면과 맞도록 뒤집어 굽는다
  vec2 p=vec2(vUv.x,1.0-vUv.y)*uSize/uDpi;
  outColor=vec4(fibre(p)/2.41,fibre(p*0.7)/2.41,smoothstep(0.982,1.0,noise(p*0.9+31.0)),smoothstep(0.62,0.98,noise(p*2.3)));
}
