// Renders block models and extruded item sprites to transparent PNGs, one per prop, for compose.py.
//
//   THREE=/path/to/three/build/three.module.js CREATE_ASSETS=/unpacked/create/assets \
//   MC_ASSETS=/unpacked/minecraft/assets node render_props.mjs <props.json> <out_dir> [size]
//
// props.json: { "<name>": { "models": ["dynamo", "dynamo/rotor"], "rot": [pitch, yaw, roll] }
//                       | { "item": "triode", "rot": [...] } }
// Models are named under voltaic's models/block, or as "ns:path". Rotation is in degrees: yaw, then pitch, then roll.
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT || 'playwright');
const [propsFile, outDir, sizeArg] = process.argv.slice(2);
const SIZE = Number(sizeArg || 900);
const HERE = path.dirname(new URL(import.meta.url).pathname);
const ROOTS = [path.resolve(HERE, '../../../mod/src/main/resources/assets'), process.env.CREATE_ASSETS, process.env.MC_ASSETS].filter(Boolean);
fs.mkdirSync(outDir, { recursive: true });

function find(ref, kind, ext, defNs) {
  const [ns, p] = ref.includes(':') ? ref.split(':') : [defNs, ref];
  for (const r of ROOTS) { const f = path.join(r, ns, kind, p + ext); if (fs.existsSync(f)) return f; }
  throw new Error(`missing ${kind} ${ref}`);
}
function loadModel(ref) {
  const full = ref.includes(':') ? ref : 'voltaic:block/' + ref;
  const m = JSON.parse(fs.readFileSync(find(full, 'models', '.json', 'minecraft')));
  if (m.elements || !m.parent) return m;
  const p = loadModel(m.parent.includes(':') ? m.parent : 'minecraft:' + m.parent);
  return { ...p, ...m, elements: p.elements, textures: { ...p.textures, ...m.textures } };
}

const page_js = () => {
  const T = window.THREE;
  const SIDES = {
    north: (a, b) => [[b[0], b[1], a[2]], [a[0], b[1], a[2]], [a[0], a[1], a[2]], [b[0], a[1], a[2]]],
    south: (a, b) => [[a[0], b[1], b[2]], [b[0], b[1], b[2]], [b[0], a[1], b[2]], [a[0], a[1], b[2]]],
    west: (a, b) => [[a[0], b[1], a[2]], [a[0], b[1], b[2]], [a[0], a[1], b[2]], [a[0], a[1], a[2]]],
    east: (a, b) => [[b[0], b[1], b[2]], [b[0], b[1], a[2]], [b[0], a[1], a[2]], [b[0], a[1], b[2]]],
    up: (a, b) => [[a[0], b[1], a[2]], [b[0], b[1], a[2]], [b[0], b[1], b[2]], [a[0], b[1], b[2]]],
    down: (a, b) => [[a[0], a[1], b[2]], [b[0], a[1], b[2]], [b[0], a[1], a[2]], [a[0], a[1], a[2]]],
  };
  const defUv = (d, a, b) => ({
    north: [16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]], south: [a[0], 16 - b[1], b[0], 16 - a[1]],
    west: [a[2], 16 - b[1], b[2], 16 - a[1]], east: [16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]],
    up: [a[0], a[2], b[0], b[2]], down: [a[0], 16 - b[2], b[0], 16 - a[2]] })[d];
  const turn = (p, r) => {
    if (!r) return p;
    const ax = 'xyz'.indexOf(r.axis), [i, j] = [[1, 2], [2, 0], [0, 1]][ax], t = r.angle * Math.PI / 180;
    const k = r.rescale ? 1 / Math.cos(t) : 1, q = [...p], u = p[i] - r.origin[i], v = p[j] - r.origin[j];
    q[i] = r.origin[i] + k * (u * Math.cos(t) - v * Math.sin(t)); q[j] = r.origin[j] + k * (u * Math.sin(t) + v * Math.cos(t));
    return q;
  };
  const cache = {};
  async function tex(url) {
    if (cache[url]) return cache[url];
    const img = new Image(); img.src = url; await img.decode();
    const h = Math.min(img.height, img.width * (img.height % img.width === 0 && img.height > img.width ? 1 : 99));
    const c = document.createElement('canvas'); c.width = img.width; c.height = h;
    const x = c.getContext('2d'); x.drawImage(img, 0, 0);
    const t = new T.CanvasTexture(c); t.magFilter = T.NearestFilter; t.minFilter = T.NearestFilter;
    t.generateMipmaps = false; t.flipY = false; t.colorSpace = T.SRGBColorSpace;
    return cache[url] = { t, w: c.width, h, d: x.getImageData(0, 0, c.width, h).data };
  }
  // Vanilla block light, in model space, with a little more contrast between the sides so props read at small size.
  const light = (n) => n.x * n.x * 0.56 + n.z * n.z * 0.84 + n.y * n.y * (n.y > 0 ? 1.06 : 0.42);
  const mat = (map, s, tr) => { const m = new T.MeshBasicMaterial({ map, transparent: tr, alphaTest: tr ? 0.01 : 0.5, depthWrite: !tr });
    m.color.setRGB(s, s, s, T.SRGBColorSpace); return m; };
  async function model(m, urls) {
    const g = new T.Group();
    const res = (r) => { for (let i = 0; i < 6 && r.startsWith('#'); i++) r = m.textures[r.slice(1)]; return r; };
    for (const e of m.elements) for (const [d, f] of Object.entries(e.faces)) {
      const X = await tex(urls[res(f.texture)]);
      let [u1, v1, u2, v2] = f.uv || defUv(d, e.from, e.to);
      let tr = false;
      const x0 = Math.floor(Math.min(u1, u2) * X.w / 16), x1 = Math.ceil(Math.max(u1, u2) * X.w / 16);
      const y0 = Math.floor(Math.min(v1, v2) * X.h / 16), y1 = Math.ceil(Math.max(v1, v2) * X.h / 16);
      for (let y = y0; y < y1; y++) for (let x = x0; x < x1; x++) { const a = X.d[(y * X.w + x) * 4 + 3]; if (a > 8 && a < 250) tr = true; }
      const c = SIDES[d](e.from, e.to).map((p) => turn(p, e.rotation));
      let uv = [[u1, v1], [u2, v1], [u2, v2], [u1, v2]];
      for (let r = (f.rotation || 0) / 90; r > 0; r--) uv = [uv[3], uv[0], uv[1], uv[2]];
      const mid = [0, 1, 2].map((k) => c.reduce((s, p) => s + p[k], 0) / 4), pos = [], uvs = [];
      for (const i of [0, 3, 2, 0, 2, 1]) { pos.push(...c[i].map((q, k) => q - mid[k])); uvs.push(uv[i][0] / 16, uv[i][1] / 16); }
      const b = new T.BufferGeometry();
      b.setAttribute('position', new T.Float32BufferAttribute(pos, 3)); b.setAttribute('uv', new T.Float32BufferAttribute(uvs, 2));
      const V = (i) => new T.Vector3(...c[i]);
      const n = V(3).sub(V(0)).cross(V(1).sub(V(0))).normalize();
      const s = e.shade === false || (e.neoforge_data && e.neoforge_data.block_light >= 15) ? 1 : light(n);
      const mesh = new T.Mesh(b, mat(X.t, s, tr)); mesh.position.set(...mid); g.add(mesh);
    }
    return g;
  }
  // An item sprite one pixel thick, as it looks in hand.
  async function sprite(url) {
    const X = await tex(url), g = new T.Group(), k = 16 / X.w, op = (x, y) => x >= 0 && y >= 0 && x < X.w && y < X.h && X.d[(y * X.w + x) * 4 + 3] > 100;
    for (let y = 0; y < X.h; y++) for (let x = 0; x < X.w; x++) {
      if (!op(x, y)) continue;
      const i = (y * X.w + x) * 4, ms = [[1, 0], [-1, 0], [0, -1], [0, 1], null, null].map((o, q) => {
        const s = [0.6, 0.6, 0.9, 0.45, 1, 1][q], m = new T.MeshBasicMaterial();
        m.color.setRGB(X.d[i] / 255 * s, X.d[i + 1] / 255 * s, X.d[i + 2] / 255 * s, T.SRGBColorSpace);
        m.visible = !o || !op(x + o[0], y + o[1]); return m; });
      const b = new T.Mesh(new T.BoxGeometry(k, k, 1), ms); b.position.set((x + .5) * k, 16 - (y + .5) * k, 8); g.add(b);
    }
    return g;
  }
  let R;
  window.draw = async (spec, urls, size) => {
    R ||= new T.WebGLRenderer({ canvas: document.getElementById('c'), antialias: true, alpha: true, preserveDrawingBuffer: true });
    R.setClearColor(0, 0); R.setSize(size, size, false);
    const inner = new T.Group();
    if (spec.item) inner.add(await sprite(urls[spec.item]));
    for (const m of spec.data || []) inner.add(await model(m, urls));
    const c = new T.Box3().setFromObject(inner).getCenter(new T.Vector3()); inner.position.copy(c).negate();
    const [px, py, pz] = spec.rot.map((a) => a * Math.PI / 180);
    const piv = new T.Group(); piv.add(inner); piv.rotation.set(px, py, pz, 'ZXY');
    const scene = new T.Scene(); scene.add(piv); scene.updateMatrixWorld(true);
    // Fit: the smallest camera distance that keeps every corner in frame.
    const cam = new T.PerspectiveCamera(22, 1, 1, 2000), t = Math.tan(11 * Math.PI / 180) * 0.97; let dist = 0; const v = new T.Vector3();
    inner.traverse((o) => { if (!o.isMesh) return; const p = o.geometry.attributes.position;
      for (let i = 0; i < p.count; i++) { v.fromBufferAttribute(p, i).applyMatrix4(o.matrixWorld); dist = Math.max(dist, v.z + Math.max(Math.abs(v.x), Math.abs(v.y)) / t); } });
    cam.position.z = dist; R.render(scene, cam);
    return document.getElementById('c').toDataURL('image/png');
  };
};

const props = JSON.parse(fs.readFileSync(propsFile));
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.log('[page]', e.message));
await page.route('**/*', (r) => new URL(r.request().url()).pathname === '/three.js'
  ? r.fulfill({ contentType: 'text/javascript', body: fs.readFileSync(process.env.THREE) })
  : r.fulfill({ contentType: 'text/html', body: `<canvas id="c"></canvas><script type="module">import * as T from '/three.js'; window.THREE = T; (${page_js})();</script>` }));
await page.goto('http://render.local/');
await page.waitForFunction(() => window.draw);
const png = (f) => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
for (const [name, spec] of Object.entries(props)) {
  const urls = {}, s = { ...spec };
  if (s.item) urls[s.item] = png(find(s.item.includes(':') ? s.item : 'voltaic:item/' + s.item, 'textures', '.png'));
  else {
    s.data = s.models.map((m) => typeof m === 'string' ? loadModel(m) : m);
    for (const m of s.data) for (const t of Object.values(m.textures)) if (!t.startsWith('#')) {
      try { urls[t] = png(find(t, 'textures', '.png', 'minecraft')); } catch (e) { console.log(name, e.message); } }
  }
  const out = await page.evaluate(([a, b, c]) => window.draw(a, b, c), [s, urls, SIZE]);
  fs.writeFileSync(path.join(outDir, name + '.png'), Buffer.from(out.split(',')[1], 'base64'));
}
await browser.close();
