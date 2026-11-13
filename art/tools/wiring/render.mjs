// Renders Minecraft Java block/item model JSONs with three.js in headless Chromium
// and saves screenshots from several angles, mimicking Minecraft's face shading
// (up 1.0, down 0.5, north/south 0.8, east/west 0.6; shade:false = 1.0) and
// back-face culling, so broken UVs, missing faces and z-fighting show up.
//
// Usage (from repo root):
//   THREE=/path/to/node_modules/three/build/three.module.js \
//   node art/tools/wiring/render.mjs <out_dir> <block|item>/<name> ...
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)('playwright');
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../../..');
const ASSETS = path.join(ROOT, 'mod/src/main/resources/assets');
const THREE = process.env.THREE;
const [outDir, ...models] = process.argv.slice(2);
fs.mkdirSync(outDir, { recursive: true });

const VIEWS = [
  { tag: 'front', yaw: 200, pitch: 22 },
  { tag: 'back', yaw: 20, pitch: 28 },
  { tag: 'below', yaw: 135, pitch: -35 },
  { tag: 'top', yaw: 300, pitch: 60 },
  { tag: 'close', yaw: 215, pitch: 12, dist: 30, lookY: 'auto' },
];

const html = `<!doctype html><html><body style="margin:0;background:#6b7280">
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
window.render = async (model, texData, view, dark) => {
  const renderer = new THREE.WebGLRenderer({canvas: document.getElementById('c'), antialias: true, preserveDrawingBuffer: true});
  renderer.setClearColor(dark ? 0x1b1d22 : 0x8a919c);
  const scene = new THREE.Scene();
  const texCache = {};
  const imgs = {};
  for (const [k, url] of Object.entries(texData)) {
    const img = new Image(); img.src = url; await img.decode(); imgs[k] = img;
    const t = new THREE.Texture(img); t.magFilter = t.minFilter = THREE.NearestFilter;
    t.generateMipmaps = false; t.colorSpace = THREE.SRGBColorSpace; t.needsUpdate = true; texCache[k] = t;
  }
  const resolve = (ref) => { let r = ref; for (let i=0;i<5 && r.startsWith('#');i++) r = model.textures[r.slice(1)]; return r; };
  const grp = new THREE.Group();
  for (const e of model.elements) {
    for (const [d, face] of Object.entries(e.faces)) {
      const tex = resolve(face.texture);
      const img = imgs[tex];
      const [u1,v1,u2,v2] = face.uv;
      // is any texel of this face translucent?
      const cv = document.createElement('canvas'); cv.width = img.width; cv.height = img.height;
      const cx = cv.getContext('2d'); cx.drawImage(img,0,0);
      const sx = img.width/16, sy = img.height/16;
      const px = cx.getImageData(Math.floor(Math.min(u1,u2)*sx), Math.floor(Math.min(v1,v2)*sy),
        Math.max(1,Math.round(Math.abs(u2-u1)*sx)), Math.max(1,Math.round(Math.abs(v2-v1)*sy))).data;
      let translucent = false;
      for (let i=3;i<px.length;i+=4) if (px[i] > 8 && px[i] < 250) { translucent = true; break; }
      const c = corners(d, e.from, e.to);
      const uvs = [[u1,v1],[u2,v1],[u2,v2],[u1,v2]];
      const pos = [], uv = [];
      for (const idx of [0,3,2,0,2,1]) { pos.push(...c[idx]); uv.push(uvs[idx][0]/16, 1-uvs[idx][1]/16); }
      const g = new THREE.BufferGeometry();
      g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
      g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
      const s = e.shade === false ? 1.0 : SH[d];
      const m = new THREE.MeshBasicMaterial({map: texCache[tex], color: new THREE.Color(s,s,s), side: THREE.FrontSide,
        transparent: translucent, alphaTest: translucent ? 0.01 : 0.5, depthWrite: !translucent});
      const mesh = new THREE.Mesh(g, m);
      if (e.rotation) {
        const o = e.rotation.origin, a = THREE.MathUtils.degToRad(e.rotation.angle);
        const piv = new THREE.Group(); piv.position.set(...o);
        mesh.position.set(-o[0],-o[1],-o[2]);
        piv.rotation[e.rotation.axis] = a; piv.add(mesh); grp.add(piv);
      } else grp.add(mesh);
    }
  }
  grp.position.set(-8,-8,-8);
  scene.add(grp);
  // reference: the 16 px block outline
  const box = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(16,16,16)),
    new THREE.LineBasicMaterial({color: dark ? 0x3b4250 : 0x5d6470}));
  scene.add(box);
  const cam = new THREE.PerspectiveCamera(30, 1, 1, 500);
  const yaw = THREE.MathUtils.degToRad(view.yaw), pit = THREE.MathUtils.degToRad(view.pitch);
  const r = view.dist || 46;
  cam.position.set(r*Math.cos(pit)*Math.sin(yaw), r*Math.sin(pit), r*Math.cos(pit)*Math.cos(yaw));
  let ly = view.lookY || 0;
  if (ly === 'auto') { let lo = 16, hi = 0; for (const e of model.elements) { lo = Math.min(lo, e.from[1]); hi = Math.max(hi, e.to[1]); } ly = (lo + hi) / 2 - 8; }
  cam.lookAt(0, ly, 0);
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

for (const spec of models) {
  const [kind, name] = spec.split('/');
  const model = JSON.parse(fs.readFileSync(path.join(ASSETS, `voltaic/models/${kind}/${name}.json`)));
  const texData = {};
  for (const ref of Object.values(model.textures)) {
    if (ref.startsWith('#')) continue;
    const [ns, p] = ref.split(':');
    texData[ref] = 'data:image/png;base64,' + fs.readFileSync(path.join(ASSETS, ns, 'textures', p + '.png')).toString('base64');
  }
  const dark = name.endsWith('_on');
  for (const v of VIEWS) {
    await page.evaluate(([m, t, v, d]) => window.render(m, t, v, d), [model, texData, v, dark]);
    const file = path.join(outDir, `${name}-${v.tag}.png`);
    await page.locator('#c').screenshot({ path: file });
    console.log('saved', file);
  }
}
await browser.close();
