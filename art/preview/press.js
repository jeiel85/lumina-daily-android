// 앱의 Paper.kt 와 같은 순서로 찍는다: 종이결(grain.frag)을 한 번 굽고, 판과 함께 paper.frag 로 그린다
const raw=async n=>(await fetch('/raw/'+n)).text();
const paper=await raw('paper.frag'),grain=await raw('grain.frag');
const vert=`#version 300 es
out vec2 vUv;void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);vUv=vec2(p.x,1.-p.y);gl_Position=vec4(p*2.-1.,0,1);}`;

/** im 판을 v 의 빛으로 찍은 canvas 를 body 에 붙이고 돌려준다. dp 는 1dp 의 픽셀 수, css 는 보이는 높이 */
export function print(im,v,dp,css){
 const W=im.width,H=im.height,c=document.createElement('canvas');c.width=W;c.height=H;c.style.height=css+'px';document.body.append(c);
 const g=c.getContext('webgl2',{preserveDrawingBuffer:true});
 const program=frag=>{const pr=g.createProgram();
  for(const [t,s] of [[g.VERTEX_SHADER,vert],[g.FRAGMENT_SHADER,frag]]){const o=g.createShader(t);g.shaderSource(o,s);g.compileShader(o);if(!g.getShaderParameter(o,g.COMPILE_STATUS))console.log('ERR',g.getShaderInfoLog(o));g.attachShader(pr,o)}
  g.linkProgram(pr);g.useProgram(pr);return (n,...a)=>g['uniform'+a.length+'f'](g.getUniformLocation(pr,n),...a)};
 const texture=unit=>{const t=g.createTexture();g.activeTexture(g.TEXTURE0+unit);g.bindTexture(g.TEXTURE_2D,t);
  for(const q of [g.TEXTURE_MIN_FILTER,g.TEXTURE_MAG_FILTER])g.texParameteri(g.TEXTURE_2D,q,g.LINEAR);for(const q of [g.TEXTURE_WRAP_S,g.TEXTURE_WRAP_T])g.texParameteri(g.TEXTURE_2D,q,g.CLAMP_TO_EDGE);return t};
 g.viewport(0,0,W,H);
 const t=texture(1);g.texImage2D(g.TEXTURE_2D,0,g.RGBA8,W,H,0,g.RGBA,g.UNSIGNED_BYTE,null);
 const fb=g.createFramebuffer();g.bindFramebuffer(g.FRAMEBUFFER,fb);g.framebufferTexture2D(g.FRAMEBUFFER,g.COLOR_ATTACHMENT0,g.TEXTURE_2D,t,0);
 let u=program(grain);u('uSize',W,H);u('uDpi',dp);g.drawArrays(g.TRIANGLES,0,3);g.bindFramebuffer(g.FRAMEBUFFER,null);
 texture(0);g.texImage2D(g.TEXTURE_2D,0,g.RGBA,g.RGBA,g.UNSIGNED_BYTE,im);
 u=program(paper);for(const [n,i] of [['uPress',0],['uGrain',1]])g.uniform1i(g.getUniformLocation(g.getParameter(g.CURRENT_PROGRAM),n),i);
 u('uSize',W,H);u('uLight',...v.l);u('uHeight',v.h);u('uOpen',v.open??1);u('uLamp',v.lamp);u('uDpi',dp);u('uPaper',...v.p);u('uInk',.12,.115,.13);u('uSun',...v.s);u('uShade',...v.d);g.drawArrays(g.TRIANGLES,0,3);return c;
}
