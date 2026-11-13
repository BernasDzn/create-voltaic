// Renderer for controller-anchored multiblocks that use several textures (like the power
// transformer: main atlas "#0" + radiator atlas "#1"). Same face shading and UV rules as
// render_multiblock.mjs, plus a 1-block grid over the footprint and the controller in yellow.
//
//   node art/tools/render_transformer.mjs <out_prefix> <block.json> [<partial.json>]
//
// Env: THREE_DIR (default ./node_modules/three), PLAYWRIGHT, ASSETS (assets/voltaic dir),
//      PIVOT ("12.5,11.5,1.75"), PARTIAL_ANGLE (deg about Z), CELLS ("0,1,0,1,0,1"),
//      ITEM (item model JSON, for the "gui" view), VIEWS (comma list), SUFFIX (appended to names).
// Texture variables are resolved through the model's "parent" chain, so a variant model that only
// overrides a texture (power_transformer_hot.json) renders with its own textures.
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const { chromium } = require(process.env.PLAYWRIGHT || 'playwright');
const [outPrefix, blockPath, ...partials] = process.argv.slice(2);
const threeDir = process.env.THREE_DIR || path.resolve('node_modules/three');
const assets = process.env.ASSETS || 'mod/src/main/resources/assets/voltaic';

// Load a model, merging its parent chain (elements from the nearest model that has them,
// textures overridden child-first), and resolve "#n" -> data URL.
function loadModel(p) {
  const m = JSON.parse(fs.readFileSync(p, 'utf8'));
  let merged = { textures: {}, elements: null };
  if (m.parent && m.parent.startsWith('voltaic:')) {
    merged = loadModel(path.join(assets, 'models', m.parent.slice('voltaic:'.length) + '.json'));
  }
  return { textures: { ...merged.textures, ...(m.textures || {}) }, elements: m.elements || merged.elements };
}
function withTextures(m) {
  const tex = {};
  for (const [k, v] of Object.entries(m.textures)) {
    if (k === 'particle') continue;
    const f = path.join(assets, 'textures', v.slice('voltaic:'.length) + '.png');
    tex['#' + k] = 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
  }
  return { elements: m.elements, tex };
}

const payload = {
  block: withTextures(loadModel(blockPath)),
  partials: partials.map(p => withTextures(loadModel(p))),
  pivot: (process.env.PIVOT || '12.5,11.5,1.75').split(',').map(Number),
  cells: (process.env.CELLS || '0,1,0,1,0,1').split(',').map(Number),
  item: process.env.ITEM ? JSON.parse(fs.readFileSync(process.env.ITEM, 'utf8')) : null,
};

const page = `<!doctype html><html><body style="margin:0;background:#8fa3b3">
<script type="importmap">{"imports":{"three":"/three/build/three.module.js"}}</script>
<script type="module">
import * as THREE from 'three';
const data = await (await fetch('/payload.json')).json();
const FACES = {
  north:{n:[2,-1],u:[0,-1],v:[1,-1]}, south:{n:[2,1],u:[0,1],v:[1,-1]},
  west:{n:[0,-1],u:[2,1],v:[1,-1]},  east:{n:[0,1],u:[2,-1],v:[1,-1]},
  up:{n:[1,1],u:[0,1],v:[2,1]},      down:{n:[1,-1],u:[0,1],v:[2,-1]},
};
const matCache = {};
async function material(url) {
  if (matCache[url]) return matCache[url];
  const tex = await new THREE.TextureLoader().loadAsync(url);
  tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter;
  tex.flipY = false; tex.colorSpace = THREE.SRGBColorSpace;
  return matCache[url] = new THREE.MeshBasicMaterial({map: tex, vertexColors: true, alphaTest: 0.1});
}
async function buildModel(model) {
  const byTex = {};
  for (const e of model.elements) {
    const a = e.from, b = e.to;
    for (const [fname, fd] of Object.entries(e.faces || {})) {
      const f = FACES[fname];
      const G = byTex[fd.texture] ||= {pos: [], uv: [], col: [], idx: []};
      const corner = (tu, tv) => {
        const p = [0,0,0];
        p[f.n[0]] = f.n[1] > 0 ? b[f.n[0]] : a[f.n[0]];
        for (const [[ax, s], t] of [[f.u, tu], [f.v, tv]])
          p[ax] = s > 0 ? a[ax] + (b[ax]-a[ax])*t : b[ax] - (b[ax]-a[ax])*t;
        if (e.rotation) {
          const o = e.rotation.origin, ax = 'xyz'.indexOf(e.rotation.axis);
          const ang = e.rotation.angle * Math.PI / 180, c = Math.cos(ang), s = Math.sin(ang);
          const [i, j] = [[1,2],[2,0],[0,1]][ax];
          const qi = p[i]-o[i], qj = p[j]-o[j];
          p[i] = o[i] + qi*c - qj*s; p[j] = o[j] + qi*s + qj*c;
        }
        return p.map(x => x/16);
      };
      const base = G.pos.length/3;
      const [u1,v1,u2,v2] = fd.uv;
      for (const [tu,tv] of [[0,0],[1,0],[1,1],[0,1]]) {
        G.pos.push(...corner(tu,tv));
        G.uv.push((u1 + (u2-u1)*tu)/16, (v1 + (v2-v1)*tv)/16);
      }
      const p0 = corner(0,0), p1 = corner(1,0), p3 = corner(0,1);
      const n = new THREE.Vector3(...p1).sub(new THREE.Vector3(...p0))
        .cross(new THREE.Vector3(...p3).sub(new THREE.Vector3(...p0))).normalize().negate();
      const sh = Math.min(1, n.x*n.x*0.6 + n.z*n.z*0.8 + n.y*n.y*(n.y > 0 ? 1.0 : 0.5));
      for (let k=0;k<4;k++) G.col.push(sh,sh,sh);
      G.idx.push(base, base+2, base+1, base, base+3, base+2);
    }
  }
  const grp = new THREE.Group();
  for (const [t, G] of Object.entries(byTex)) {
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(G.pos, 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(G.uv, 2));
    g.setAttribute('color', new THREE.Float32BufferAttribute(G.col, 3));
    g.setIndex(G.idx);
    grp.add(new THREE.Mesh(g, await material(model.tex[t])));
  }
  return grp;
}

const renderer = new THREE.WebGLRenderer({antialias: true, preserveDrawingBuffer: true});
renderer.setSize(800, 800); renderer.setPixelRatio(1);
renderer.outputColorSpace = THREE.SRGBColorSpace;
document.body.appendChild(renderer.domElement);
const scene = new THREE.Scene();
scene.background = new THREE.Color(0x8fa3b3);
const block = await buildModel(data.block);
const pv = data.pivot.map(x => x/16);
const parts = [];
for (const m of data.partials) {
  const mesh = await buildModel(m); mesh.position.set(-pv[0], -pv[1], -pv[2]);
  const g = new THREE.Group(); g.position.set(...pv); g.add(mesh); parts.push(g);
}
const world = new THREE.Group();
world.add(block); parts.forEach(p => world.add(p));
const [x0,x1,y0,y1,z0,z1] = data.cells;
const pts = [];
for (let x = x0; x <= x1+1; x++) for (let y = y0; y <= y1+1; y++) pts.push(x, y, z0, x, y, z1+1);
for (let x = x0; x <= x1+1; x++) for (let z = z0; z <= z1+1; z++) pts.push(x, y0, z, x, y1+1, z);
for (let y = y0; y <= y1+1; y++) for (let z = z0; z <= z1+1; z++) pts.push(x0, y, z, x1+1, y, z);
const lg = new THREE.BufferGeometry(); lg.setAttribute('position', new THREE.Float32BufferAttribute(pts, 3));
const grid = new THREE.LineSegments(lg, new THREE.LineBasicMaterial({color: 0xffffff, transparent: true, opacity: 0.35, depthTest: false}));
world.add(grid);
const ground = new THREE.GridHelper(8, 8, 0x5a6b78, 0x5a6b78);
ground.position.set(1, -0.001, 1);
world.add(ground);
const ctrl = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.BoxGeometry(1.002, 1.002, 1.002)),
  new THREE.LineBasicMaterial({color: 0xffd23c, depthTest: false}));
ctrl.position.set(0.5, 0.5, 0.5);
world.add(ctrl);
scene.add(world);
const itemRoot = new THREE.Group();
let slot = null;
if (data.item && data.item.display && data.item.display.gui) {
  const d = data.item.display.gui;
  const inner = new THREE.Group(); inner.add(await buildModel(data.block));
  inner.position.set(-0.5, -0.5, -0.5);   // vanilla shifts the model by -0.5 blocks after the transform
  const tr = new THREE.Group(); tr.add(inner);
  itemRoot.position.set(...d.translation.map(t => t/16));
  itemRoot.rotation.set(...d.rotation.map(a => a*Math.PI/180), 'XYZ');
  itemRoot.scale.set(...d.scale);
  // vanilla: translate, rotate, scale, then -0.5 offset (inside the scaled frame)
  itemRoot.add(tr);
  slot = new THREE.LineSegments(new THREE.EdgesGeometry(new THREE.PlaneGeometry(1, 1)),
    new THREE.LineBasicMaterial({color: 0x333333}));
  scene.add(slot);
}
itemRoot.visible = false; scene.add(itemRoot);
const camera = new THREE.PerspectiveCamera(30, 1, 0.1, 100);
const ortho = new THREE.OrthographicCamera(-0.6, 0.6, 0.6, -0.6, 0.1, 100);
window.renderView = (view, ang) => {
  const d = 6.2, c = [1, 0.95, 1];
  const views = {
    front: [0, 1.0, -d], iso_nw: [-d*0.62, d*0.5, -d*0.62], iso_se: [d*0.62, d*0.5, d*0.62],
    iso_ne: [d*0.62, d*0.5, -d*0.62], back: [-d*0.35, d*0.4, d*0.85], top: [0.01, d, 0.01],
    tap: [0.15, 0.1, -2.2],
  };
  parts.forEach(p => p.rotation.z = ang * Math.PI/180);
  if (view === 'gui') {
    world.visible = false; itemRoot.visible = true; if (slot) slot.visible = true;
    ortho.position.set(0, 0, 10); ortho.lookAt(0, 0, 0);
    renderer.render(scene, ortho);
  } else {
    world.visible = true; itemRoot.visible = false; if (slot) slot.visible = false;
    const solo = view === 'partial';
    block.visible = !solo; grid.visible = ctrl.visible = ground.visible = !solo && view !== 'tap';
    let cc = c, v = views[view];
    if (solo || view === 'tap') { cc = [12.5/16, 12/16, 0.1]; v = solo ? [0.6, 0.5, -1.4] : views.tap; }
    camera.position.set(v[0]+cc[0], v[1]+cc[1], v[2]+cc[2]); camera.lookAt(...cc);
    renderer.render(scene, camera);
  }
  return renderer.domElement.toDataURL('image/png');
};
window.ready = true;
</script></body></html>`;

const server = http.createServer((req, res) => {
  if (req.url === '/') { res.setHeader('content-type', 'text/html'); return res.end(page); }
  if (req.url === '/payload.json') { res.setHeader('content-type', 'application/json'); return res.end(JSON.stringify(payload)); }
  if (req.url.startsWith('/three/')) {
    res.setHeader('content-type', 'text/javascript');
    return res.end(fs.readFileSync(path.join(threeDir, req.url.slice('/three/'.length))));
  }
  res.statusCode = 404; res.end();
});
await new Promise(r => server.listen(0, r));
const browser = await chromium.launch({args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
const pg = await browser.newPage({viewport: {width: 800, height: 800}});
pg.on('console', m => console.log('[page]', m.text()));
pg.on('pageerror', e => console.log('[page error]', e.message));
await pg.goto(`http://localhost:${server.address().port}/`);
await pg.waitForFunction(() => window.ready === true, null, {timeout: 60000});
const views = (process.env.VIEWS || 'front,iso_nw,iso_se,back' + (partials.length ? ',partial' : '') + (payload.item ? ',gui' : '')).split(',');
for (const v of views) {
  const url = await pg.evaluate(([v, a]) => window.renderView(v, a), [v, Number(process.env.PARTIAL_ANGLE || 0)]);
  const out = `${outPrefix}-${v}${process.env.SUFFIX || ''}.png`;
  fs.mkdirSync(path.dirname(out), {recursive: true});
  fs.writeFileSync(out, Buffer.from(url.split(',')[1], 'base64'));
  console.log('wrote', out);
}
await browser.close();
server.close();
