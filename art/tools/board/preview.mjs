// Draws boards and board parts outside the game, with the game's face shading, in headless Chromium.
//
//   THREE=/path/to/three/build/three.module.js node art/tools/board/preview.mjs scene.json out.png
//
// scene.json: { width, height, scale, camera: {at: [x, y, z], from: [x, y, z], fov}, background,
//   things: [{model, at: [16 numbers, column by column, model pixels], tint: 0xRRGGBB, alpha, lit, add}],
//   planes: [{image, quads: [[12 numbers, 8 uvs, shade]], cutout}] }
// A model is a name under models/block/board, or a path under assets/voltaic/models.
import { createRequire } from 'node:module';
const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT || 'playwright');
import fs from 'node:fs';
import path from 'node:path';

const ROOT = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../../..');
const ASSETS = path.join(ROOT, 'mod/src/main/resources/assets');
const [sceneFile, outFile] = process.argv.slice(2);
const scene = JSON.parse(fs.readFileSync(sceneFile, 'utf8'));

const textures = {};
function texture(ref) {
  const [ns, p] = ref.includes(':') ? ref.split(':') : ['minecraft', ref];
  for (const base of [ASSETS, ...(process.env.REF_ASSETS || '').split(':')]) {
    const f = path.join(base, ns, 'textures', p + '.png');
    if (fs.existsSync(f)) return f;
  }
  throw new Error('no texture ' + ref);
}
const models = {};
function model(name) {
  return models[name] ??= JSON.parse(fs.readFileSync(path.join(ASSETS, 'voltaic/models', name.includes('/') ? name + '.json' : `block/board/${name}.json`)));
}
function corners(d, [x1, y1, z1], [x2, y2, z2]) {
  return {
    north: [[x2, y2, z1], [x1, y2, z1], [x1, y1, z1], [x2, y1, z1]], south: [[x1, y2, z2], [x2, y2, z2], [x2, y1, z2], [x1, y1, z2]],
    west: [[x1, y2, z1], [x1, y2, z2], [x1, y1, z2], [x1, y1, z1]], east: [[x2, y2, z2], [x2, y2, z1], [x2, y1, z1], [x2, y1, z2]],
    up: [[x1, y2, z1], [x2, y2, z1], [x2, y2, z2], [x1, y2, z2]], down: [[x1, y1, z2], [x2, y1, z2], [x2, y1, z1], [x1, y1, z1]],
  }[d];
}
const batches = {};
function quad(key, img, blend, pts, uvs, rgb, alpha) {
  const b = batches[key] ??= { img, blend, pos: [], uv: [], col: [] };
  for (const i of [0, 3, 2, 0, 2, 1]) {
    b.pos.push(...pts[i]);
    b.uv.push(...uvs[i]);
    b.col.push(...rgb, alpha);
  }
}
const apply = (m, [x, y, z]) => [m[0] * x + m[4] * y + m[8] * z + m[12], m[1] * x + m[5] * y + m[9] * z + m[13], m[2] * x + m[6] * y + m[10] * z + m[14]];
for (const t of scene.things ?? []) {
  const m = model(t.model);
  const o = t.origin ?? [8, 0, 8];
  for (const e of m.elements) {
    for (const [d, f] of Object.entries(e.faces)) {
      let ref = f.texture;
      while (ref.startsWith('#')) ref = m.textures[ref.slice(1)];
      const file = texture(ref);
      const c = corners(d, e.from, e.to).map((p) => apply(t.at, [p[0] - o[0], p[1] - o[1], p[2] - o[2]]));
      const a = [0, 1, 2].map((k) => c[1][k] - c[0][k]), b = [0, 1, 2].map((k) => c[3][k] - c[0][k]);
      const n = [b[1] * a[2] - b[2] * a[1], b[2] * a[0] - b[0] * a[2], b[0] * a[1] - b[1] * a[0]];
      const l = Math.hypot(...n) || 1;
      let s = t.lit ? 1 : (n[0] ** 2 * 0.6 + n[2] ** 2 * 0.8 + n[1] ** 2 * (n[1] > 0 ? 1 : 0.5)) / l / l;
      if (!t.lit) s *= scene.light ?? 1;
      else if (!t.add) s = (n[0] ** 2 * 0.7 + n[2] ** 2 * 0.85 + n[1] ** 2) / l / l; // BoardScene.glowing
      const [u1, v1, u2, v2] = f.uv.map((v) => v / 16);
      const tint = t.tint ?? 0xffffff;
      const blend = t.add ? 'add' : (t.alpha !== undefined || ref.endsWith('/glass')) ? 'mix' : 'cut';
      quad(file + blend, file, blend, c, [[u1, v1], [u2, v1], [u2, v2], [u1, v2]],
        [(tint >> 16 & 255) / 255 * s, (tint >> 8 & 255) / 255 * s, (tint & 255) / 255 * s], t.alpha ?? 1);
    }
  }
}
for (const p of scene.planes ?? []) {
  const file = p.image.includes(':') ? texture(p.image) : p.image;
  for (const q of p.quads) {
    const pts = [0, 3, 6, 9].map((i) => q.slice(i, i + 3)), uvs = [12, 14, 16, 18].map((i) => q.slice(i, i + 2));
    const s = q[20] * (scene.light ?? 1);
    quad(file + 'cut', file, 'cut', pts, uvs, [s, s, s], 1);
  }
}
const files = {};
for (const b of Object.values(batches)) files[b.img] = 'data:image/png;base64,' + fs.readFileSync(b.img).toString('base64');

const html = `<!doctype html><body style="margin:0"><canvas id="c"></canvas>
<script type="importmap">{"imports":{"three":"/three.js"}}</script><script type="module">
import * as THREE from 'three';
window.draw = async (scene, batches, files) => {
  const tex = {};
  for (const [k, url] of Object.entries(files)) {
    const im = new Image(); im.src = url; await im.decode();
    const t = tex[k] = new THREE.Texture(im);
    t.magFilter = THREE.NearestFilter; t.minFilter = THREE.NearestFilter; t.flipY = false;
    t.colorSpace = THREE.NoColorSpace; t.wrapS = t.wrapT = THREE.RepeatWrapping; t.needsUpdate = true;
  }
  const r = new THREE.WebGLRenderer({canvas: document.getElementById('c'), antialias: true, preserveDrawingBuffer: true});
  r.outputColorSpace = THREE.LinearSRGBColorSpace;   // colours go to the screen as they are, as in the game
  r.setPixelRatio(scene.scale ?? 1); r.setSize(scene.width, scene.height); r.setClearColor(scene.background ?? 0x8fa3b3);
  const s = new THREE.Scene();
  const order = {cut: 0, mix: 2, add: 1};
  for (const b of batches) {
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(b.pos, 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(b.uv, 2));
    g.setAttribute('color', new THREE.Float32BufferAttribute(b.col, 4));
    const m = new THREE.MeshBasicMaterial({map: tex[b.img], vertexColors: true, transparent: b.blend !== 'cut',
      alphaTest: b.blend === 'cut' ? 0.5 : 0, depthWrite: b.blend === 'cut',
      polygonOffset: b.blend !== 'cut', polygonOffsetFactor: -2, polygonOffsetUnits: -20,
      blending: b.blend === 'add' ? THREE.AdditiveBlending : THREE.NormalBlending});
    const mesh = new THREE.Mesh(g, m); mesh.renderOrder = order[b.blend]; mesh.frustumCulled = false; s.add(mesh);
  }
  const c = scene.camera, cam = new THREE.PerspectiveCamera(c.fov ?? 40, scene.width / scene.height, 0.5, 4000);
  cam.position.set(...c.from); cam.lookAt(...c.at);
  r.render(s, cam);
  return document.getElementById('c').toDataURL('image/png');
};
</script>`;
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage();
page.on('console', (m) => console.log('[page]', m.text()));
page.on('pageerror', (e) => console.log('[pageerror]', e.message));
await page.route('**/*', (route) => {
  const u = new URL(route.request().url());
  if (u.pathname === '/three.js') return route.fulfill({ contentType: 'text/javascript', body: fs.readFileSync(process.env.THREE) });
  return route.fulfill({ contentType: 'text/html', body: html });
});
await page.goto('http://preview.local/');
await page.waitForFunction(() => window.draw);
const url = await page.evaluate(([a, b, c]) => window.draw(a, b, c), [{ ...scene, things: 0, planes: 0 }, Object.values(batches), files]);
fs.writeFileSync(outFile, Buffer.from(url.split(',')[1], 'base64'));
await browser.close();
