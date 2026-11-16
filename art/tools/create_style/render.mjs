// Renders the art/ac-machines block models (and other Java block models) with three.js in
// headless Chromium: Minecraft face shading (up 1.0, down 0.5, north/south 0.8, east/west 0.6,
// shade:false = 1.0), per-face UVs, element rotations, back-face culling, cutout and translucent
// texels (translucent faces are depth-sorted one by one). Partials can be posed at an angle.
//
//   THREE=/path/to/three/build/three.module.js \
//   node art/tools/ac_machines/render.mjs <out_dir> <name> [options]
//
// options: --partial <path under models/block, e.g. induction_motor/rotor>  (repeatable)
//          --angle <deg>   rotate partials about z through (8, 8, 8)
//          --shaft         draw a grey stand-in for Create's shaft (6,6,0)-(10,10,16)
//          --dark          night background, and non-full-bright faces drawn at 30 %
//          --views a,b,c   default front,iso_nw,iso_se,back,top (+ partial when partials given)
//          --tag <suffix>  appended to the file names
//          --bg <hex>      background colour (default 8fa3b3 by day, 15171c with --dark)
//          --axis x|y|z    axis the partials turn about through (8, 8, 8) (default z)
//          --dist <n>      camera distance (default 48); --look-y <px> raises the aim point (default 0)
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT || 'playwright');
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../../..');
const ASSETS = path.join(ROOT, 'mod/src/main/resources/assets');
const THREE = process.env.THREE;
const args = process.argv.slice(2);
const [outDir, name] = args;
const opt = { partials: [], angle: 0, shaft: false, dark: false, views: null, tag: '', bg: null, axis: 'z', dist: 48, lookY: 0 };
for (let i = 2; i < args.length; i++) {
  const a = args[i];
  if (a === '--partial') opt.partials.push(args[++i]);
  else if (a === '--angle') opt.angle = Number(args[++i]);
  else if (a === '--shaft') opt.shaft = true;
  else if (a === '--dark') opt.dark = true;
  else if (a === '--views') opt.views = args[++i].split(',');
  else if (a === '--tag') opt.tag = args[++i];
  else if (a === '--bg') opt.bg = parseInt(args[++i], 16);
  else if (a === '--axis') opt.axis = args[++i];
  else if (a === '--dist') opt.dist = Number(args[++i]);
  else if (a === '--look-y') opt.lookY = Number(args[++i]);
}
fs.mkdirSync(outDir, { recursive: true });

const VIEWS = {
  front: { yaw: 180, pitch: 12 },
  iso_nw: { yaw: 225, pitch: 30 },
  iso_se: { yaw: 45, pitch: 30 },
  back: { yaw: 10, pitch: 14 },
  top: { yaw: 200, pitch: 68 },
  partial: { yaw: 210, pitch: 25, partialOnly: true },
  partial_back: { yaw: 20, pitch: 20, partialOnly: true },
};
const views = opt.views || ['front', 'iso_nw', 'iso_se', 'back', 'top', ...(opt.partials.length ? ['partial', 'partial_back'] : [])];

const html = `<!doctype html><html><body style="margin:0">
<canvas id="c" width="640" height="640"></canvas>
<script type="importmap">{"imports":{"three":"/three.js"}}</script>
<script type="module">
import * as THREE from 'three';
const SH = {up:1.0, down:0.5, north:0.8, south:0.8, east:0.6, west:0.6};
function corners(d,f,t){const [x1,y1,z1]=f,[x2,y2,z2]=t;return {
 north:[[x2,y2,z1],[x1,y2,z1],[x1,y1,z1],[x2,y1,z1]],
 south:[[x1,y2,z2],[x2,y2,z2],[x2,y1,z2],[x1,y1,z2]],
 west:[[x1,y2,z1],[x1,y2,z2],[x1,y1,z2],[x1,y1,z1]],
 east:[[x2,y2,z2],[x2,y2,z1],[x2,y1,z1],[x2,y1,z2]],
 up:[[x1,y2,z1],[x2,y2,z1],[x2,y2,z2],[x1,y2,z2]],
 down:[[x1,y1,z2],[x2,y1,z2],[x2,y1,z1],[x1,y1,z1]]}[d];}
function rotate(p, r) {
  if (!r) return p;
  const o = r.origin, ax = 'xyz'.indexOf(r.axis), a = r.angle * Math.PI / 180;
  const [i, j] = [[1,2],[2,0],[0,1]][ax], c = Math.cos(a), s = Math.sin(a);
  const q = [...p], qi = p[i]-o[i], qj = p[j]-o[j];
  q[i] = o[i] + qi*c - qj*s; q[j] = o[j] + qi*s + qj*c; return q;
}
async function loadTex(url) {
  const img = new Image(); img.src = url; await img.decode();
  const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter;
  t.generateMipmaps = false; t.colorSpace = THREE.SRGBColorSpace; t.flipY = false; t.needsUpdate = true;
  const cv = document.createElement('canvas'); cv.width = img.width; cv.height = img.height;
  const cx = cv.getContext('2d'); cx.drawImage(img, 0, 0);
  return { t, img, data: cx.getImageData(0, 0, img.width, img.height).data };
}
function buildModel(model, texs, dark, extraRot) {
  const grp = new THREE.Group();
  const resolve = (ref) => { let r = ref; for (let i=0;i<5 && r.startsWith('#');i++) r = model.textures[r.slice(1)]; return r; };
  for (const e of model.elements) {
    for (const [d, face] of Object.entries(e.faces)) {
      const T = texs[resolve(face.texture)];
      const [u1,v1,u2,v2] = face.uv;
      const sx = T.img.width/16, sy = T.img.height/16;
      let translucent = false, x0 = Math.floor(Math.min(u1,u2)*sx), y0 = Math.floor(Math.min(v1,v2)*sy);
      const w = Math.max(1, Math.round(Math.abs(u2-u1)*sx)), h = Math.max(1, Math.round(Math.abs(v2-v1)*sy));
      for (let y=y0;y<y0+h && !translucent;y++) for (let x=x0;x<x0+w;x++) {
        const a = T.data[(y*T.img.width + x)*4 + 3]; if (a > 8 && a < 250) { translucent = true; break; } }
      let c = corners(d, e.from, e.to).map(p => rotate(rotate(p, e.rotation), extraRot));
      const ctr = [0,1,2].map(k => c.reduce((s,p) => s+p[k], 0)/4);
      const uvs = [[u1,v1],[u2,v1],[u2,v2],[u1,v2]];
      const pos = [], uv = [];
      for (const i of [0,3,2,0,2,1]) { pos.push(c[i][0]-ctr[0], c[i][1]-ctr[1], c[i][2]-ctr[2]); uv.push(uvs[i][0]/16, uvs[i][1]/16); }
      const g = new THREE.BufferGeometry();
      g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
      g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
      // shade from the (possibly rotated) normal, like vanilla
      const n = new THREE.Vector3().subVectors(new THREE.Vector3(...c[1]), new THREE.Vector3(...c[0]))
        .cross(new THREE.Vector3().subVectors(new THREE.Vector3(...c[3]), new THREE.Vector3(...c[0]))).normalize();
      let s = e.shade === false ? 1.0 : Math.min(1, n.x*n.x*0.6 + n.z*n.z*0.8 + n.y*n.y*(n.y > 0 ? 1.0 : 0.5));
      const bright = e.neoforge_data && e.neoforge_data.block_light >= 15;
      if (dark && !bright) s *= 0.3;
      const m = new THREE.MeshBasicMaterial({map: T.t, color: new THREE.Color(s,s,s), side: THREE.FrontSide,
        transparent: translucent, alphaTest: translucent ? 0.01 : 0.5, depthWrite: !translucent});
      const mesh = new THREE.Mesh(g, m); mesh.position.set(...ctr);
      grp.add(mesh);
    }
  }
  grp.position.set(-8,-8,-8);
  return grp;
}
window.render = async (block, partials, texData, view, o) => {
  const renderer = new THREE.WebGLRenderer({canvas: document.getElementById('c'), antialias: true, preserveDrawingBuffer: true});
  renderer.setClearColor(o.bg !== null ? o.bg : (o.dark ? 0x15171c : 0x8fa3b3));
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  const scene = new THREE.Scene();
  const texs = {};
  for (const [k, url] of Object.entries(texData)) texs[k] = await loadTex(url);
  if (!view.partialOnly) scene.add(buildModel(block, texs, o.dark, null));
  const rot = {axis: o.axis, angle: o.angle, origin: [8, 8, 8]};
  for (const p of partials) scene.add(buildModel(p, texs, o.dark, rot));
  if (o.shaft && !view.partialOnly) {
    const sh = new THREE.Mesh(new THREE.BoxGeometry(3.98, 3.98, 16),
      new THREE.MeshBasicMaterial({color: o.dark ? 0x2e2b27 : 0x9a9184}));
    scene.add(sh);
  }
  const box = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(16,16,16)),
    new THREE.LineBasicMaterial({color: o.dark ? 0x3b4250 : 0x5d6b78}));
  scene.add(box);
  const cam = new THREE.PerspectiveCamera(30, 1, 1, 500);
  const yaw = THREE.MathUtils.degToRad(view.yaw), pit = THREE.MathUtils.degToRad(view.pitch), r = o.dist;
  cam.position.set(r*Math.cos(pit)*Math.sin(yaw), o.lookY + r*Math.sin(pit), r*Math.cos(pit)*Math.cos(yaw));
  cam.lookAt(0, o.lookY, 0);
  renderer.render(scene, cam);
  return true;
};
</script></body></html>`;

const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage({ viewport: { width: 640, height: 640 } });
page.on('console', (m) => console.log('[page]', m.text()));
page.on('pageerror', (e) => console.log('[pageerror]', e.message));
await page.route('**/*', (route) => {
  const u = new URL(route.request().url());
  if (u.pathname === '/three.js') return route.fulfill({ contentType: 'text/javascript', body: fs.readFileSync(THREE) });
  return route.fulfill({ contentType: 'text/html', body: html });
});
await page.goto('http://render.local/');
await page.waitForFunction(() => window.render);

const MODEL_ROOT = process.env.MODEL_ROOT || path.join(ASSETS, 'voltaic/models/block');
const load = (p) => JSON.parse(fs.readFileSync(path.join(MODEL_ROOT, p + '.json')));
// Create's textures are referenced, not shipped: point CREATE_ASSETS at an unpacked Create jar's assets/.
const texFile = (ns, p) => { for (const r of [ASSETS, process.env.CREATE_ASSETS].filter(Boolean)) { const f = path.join(r, ns, 'textures', p + '.png'); if (fs.existsSync(f)) return f; } throw new Error('missing texture ' + ns + ':' + p); };
const block = load(name);
const partials = opt.partials.map(load);
const texData = {};
for (const m of [block, ...partials]) for (const ref of Object.values(m.textures)) {
  if (ref.startsWith('#')) continue;
  const [ns, p] = ref.split(':');
  texData[ref] = 'data:image/png;base64,' + fs.readFileSync(texFile(ns, p)).toString('base64');
}
for (const v of views) {
  await page.evaluate(([b, ps, t, v, o]) => window.render(b, ps, t, v, o), [block, partials, texData, VIEWS[v], opt]);
  const file = path.join(outDir, `${name}${opt.tag}-${v}.png`);
  await page.locator('#c').screenshot({ path: file });
  console.log('saved', file);
}
await browser.close();
