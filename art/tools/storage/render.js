// usage: node render.js <modelname> [outprefix]
const fs=require('fs'),path=require('path'),{chromium}=require('playwright');
const REPO='/home/user/create-voltaic', A=REPO+'/mod/src/main/resources/assets/voltaic';
const name=process.argv[2];
function load(n){let m=JSON.parse(fs.readFileSync(`${A}/models/block/${n}.json`));
  if(m.parent&&m.parent.startsWith('voltaic:')){const p=load(m.parent.split('/').pop());m={...p,...m,textures:{...p.textures,...m.textures},elements:m.elements||p.elements};}
  return m;}
const m=load(name); const tex={};
for(const [k,v] of Object.entries(m.textures)){tex[k]='data:image/png;base64,'+fs.readFileSync(`${A}/textures/block/${v.split('/').pop()}.png`).toString('base64');}
const html=`<html><body style="margin:0;background:#6d7378"><script type="importmap">{"imports":{"three":"/node_modules/three/build/three.module.js"}}</script>
<script type="module">
import * as THREE from 'three';
const M=${JSON.stringify(m)}, T=${JSON.stringify(tex)};
const R=new THREE.WebGLRenderer({antialias:false,preserveDrawingBuffer:true});R.setSize(600,600);document.body.appendChild(R.domElement);
R.setClearColor(0x6d7378);
const scene=new THREE.Scene(); const mats={};
function res(t){return t.slice(1);}
const loader=new THREE.TextureLoader(); const SH={up:1,down:.5,north:.8,south:.8,east:.6,west:.6};
async function mat(k,shade){const key=k+shade; if(mats[key])return mats[key];
  const img=new Image();img.src=T[k];await img.decode();const t=new THREE.Texture(img);t.needsUpdate=true;t.magFilter=t.minFilter=THREE.NearestFilter;t.colorSpace=THREE.SRGBColorSpace;t.generateMipmaps=false;
  return mats[key]=new THREE.MeshBasicMaterial({map:t,alphaTest:.1,color:new THREE.Color(shade,shade,shade).convertSRGBToLinear?new THREE.Color().setRGB(shade,shade,shade,THREE.SRGBColorSpace):0});}
console.log('start');const g=new THREE.Group();
for(const e of M.elements){const [x1,y1,z1]=e.from,[x2,y2,z2]=e.to; const glow=e.neoforge_data&&e.neoforge_data.block_light>=15;
 const C={north:[[x2,y2,z1],[x1,y2,z1],[x1,y1,z1],[x2,y1,z1]],south:[[x1,y2,z2],[x2,y2,z2],[x2,y1,z2],[x1,y1,z2]],
  east:[[x2,y2,z2],[x2,y2,z1],[x2,y1,z1],[x2,y1,z2]],west:[[x1,y2,z1],[x1,y2,z2],[x1,y1,z2],[x1,y1,z1]],
  up:[[x1,y2,z1],[x2,y2,z1],[x2,y2,z2],[x1,y2,z2]],down:[[x1,y1,z2],[x2,y1,z2],[x2,y1,z1],[x1,y1,z1]]};
 for(const [d,f] of Object.entries(e.faces)){const [u1,v1,u2,v2]=f.uv; const c=C[d];
  const uv=[[u1,v1],[u2,v1],[u2,v2],[u1,v2]];
  const geo=new THREE.BufferGeometry(); const idx=[0,3,2,0,2,1];
  geo.setAttribute('position',new THREE.Float32BufferAttribute(idx.flatMap(i=>c[i].map(v=>v/16-.5)),3));
  geo.setAttribute('uv',new THREE.Float32BufferAttribute(idx.flatMap(i=>[uv[i][0]/16,1-uv[i][1]/16]),2));
  g.add(new THREE.Mesh(geo,await mat(res(f.texture),glow?1:SH[d])));}}
scene.add(g);console.log('built',g.children.length);
const cam=new THREE.OrthographicCamera(-1,1,1,-1,.1,20);
window.shot=(az,el)=>{const r=5;cam.position.set(r*Math.cos(el)*Math.sin(az),r*Math.sin(el),r*Math.cos(el)*Math.cos(az));cam.lookAt(0,0,0);cam.updateProjectionMatrix();R.render(scene,cam);};
window.ready=true;
</script></body></html>`;
fs.writeFileSync('/tmp/claude-0/r/view.html',html);
(async()=>{const b=await chromium.launch();const p=await b.newPage({viewport:{width:600,height:600}});
 p.on('console',m=>console.log('console',m.text())); p.on('pageerror',e=>console.log('err',e.message));
 await p.goto('http://127.0.0.1:8765/view.html',{waitUntil:'commit'}); await p.waitForFunction('window.ready',null,{timeout:20000});
 // north is -z; az measured from +z, so az=PI looks at north face
 const views={'front':[Math.PI+0.6,0.5],'back':[0.6,0.5],'top':[Math.PI-0.5,1.1],'low':[Math.PI+0.2,0.08]};
 const out=process.argv[3]||`${REPO}/art/renders/${name}`; fs.mkdirSync(path.dirname(out),{recursive:true});
 for(const [k,[a,e]] of Object.entries(views)){await p.evaluate(([a,e])=>shot(a,e),[a,e]);await p.screenshot({path:`${out}-${k}.png`});}
 await b.close();console.log('rendered',name);})();
