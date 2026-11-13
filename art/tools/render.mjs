// Renders Minecraft Java block models with three.js in headless Chromium, the way the
// game lays out faces and UVs, so broken UVs, missing faces and z-fighting show up.
//
//   node art/tools/render.mjs <out_prefix> <texture.png> <block.json> [<partial.json> ...]
//
// Needs `three` resolvable from THREE_DIR (default: ./node_modules/three) and Playwright.
// Writes <out_prefix>-{front,iso_nw,iso_se,top,partial}.png
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const { chromium } = require(process.env.PLAYWRIGHT || 'playwright');
const [outPrefix, texPath, blockPath, ...partials] = process.argv.slice(2);
const threeDir = process.env.THREE_DIR || path.resolve('node_modules/three');

const payload = {
  tex: 'data:image/png;base64,' + fs.readFileSync(texPath).toString('base64'),
  block: JSON.parse(fs.readFileSync(blockPath, 'utf8')),
  partials: partials.map(p => JSON.parse(fs.readFileSync(p, 'utf8'))),
};

const page = `<!doctype html><html><body style="margin:0;background:#8fa3b3">
<script type="importmap">{"imports":{"three":"/three/build/three.module.js"}}</script>
<script type="module">
import * as THREE from 'three';
const data = await (await fetch('/payload.json')).json();
const FACES = {
  north:{n:[2,-1],u:[0,-1],v:[1,-1],shade:0.8}, south:{n:[2,1],u:[0,1],v:[1,-1],shade:0.8},
  west:{n:[0,-1],u:[2,1],v:[1,-1],shade:0.6},  east:{n:[0,1],u:[2,-1],v:[1,-1],shade:0.6},
  up:{n:[1,1],u:[0,1],v:[2,1],shade:1.0},      down:{n:[1,-1],u:[0,1],v:[2,-1],shade:0.5},
};
const tex = await new THREE.TextureLoader().loadAsync(data.tex);
tex.magFilter = THREE.NearestFilter; tex.minFilter = THREE.NearestFilter;
tex.flipY = false; tex.colorSpace = THREE.SRGBColorSpace;
const mat = new THREE.MeshBasicMaterial({map: tex, vertexColors: true, alphaTest: 0.1, side: THREE.FrontSide});

function buildModel(model) {
  const pos = [], uv = [], col = [], idx = [];
  for (const e of model.elements) {
    const a = e.from, b = e.to;
    for (const [fname, fd] of Object.entries(e.faces || {})) {
      const f = FACES[fname];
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
        return p.map(x => x/16 - 0.5);
      };
      const base = pos.length/3;
      const [u1,v1,u2,v2] = fd.uv;
      for (const [tu,tv] of [[0,0],[1,0],[1,1],[0,1]]) {
        pos.push(...corner(tu,tv));
        uv.push((u1 + (u2-u1)*tu)/16, (v1 + (v2-v1)*tv)/16);
      }
      // directional shade from the (possibly rotated) face normal, like vanilla
      const p0 = corner(0,0), p1 = corner(1,0), p3 = corner(0,1);
      const n = new THREE.Vector3(...p1).sub(new THREE.Vector3(...p0))
        .cross(new THREE.Vector3(...p3).sub(new THREE.Vector3(...p0))).normalize().negate();
      const sh = Math.min(1, n.x*n.x*0.6 + n.z*n.z*0.8 + n.y*n.y*(n.y > 0 ? 1.0 : 0.5));
      for (let k=0;k<4;k++) col.push(sh,sh,sh);
      idx.push(base, base+2, base+1, base, base+3, base+2);
    }
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
  g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
  g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3));
  g.setIndex(idx);
  return new THREE.Mesh(g, mat);
}

const renderer = new THREE.WebGLRenderer({antialias: false, preserveDrawingBuffer: true});
renderer.setSize(640, 640); renderer.setPixelRatio(1);
renderer.outputColorSpace = THREE.SRGBColorSpace;
document.body.appendChild(renderer.domElement);
const scene = new THREE.Scene();
scene.background = new THREE.Color(0x8fa3b3);
const block = buildModel(data.block);
const parts = data.partials.map(buildModel);
const shaft = new THREE.Mesh(new THREE.BoxGeometry(0.25, 0.25, 1.0), new THREE.MeshBasicMaterial({color: 0x9a9184}));
scene.add(block); parts.forEach(p => scene.add(p)); scene.add(shaft);
const camera = new THREE.PerspectiveCamera(30, 1, 0.1, 100);
window.renderView = (view) => {
  const d = 3.0;
  const views = {
    front: [0, 0.35, -d], iso_nw: [-d*0.62, d*0.55, -d*0.62], iso_se: [d*0.62, d*0.55, d*0.62],
    top: [0.01, d, -0.6], side: [d, 0.2, 0], below: [-d*0.5, -d*0.6, -d*0.5],
  };
  block.visible = view !== 'partial';
  shaft.visible = view !== 'partial';
  const rotAng = (window.rotorAngle || 0) * Math.PI/180;
  parts.forEach(p => p.rotation.z = rotAng);
  const v = view === 'partial' ? views.iso_nw : views[view];
  camera.position.set(...v); camera.lookAt(0, 0, 0);
  renderer.render(scene, camera);
  return renderer.domElement.toDataURL('image/png');
};
window.ready = true;
</script></body></html>`;

const server = http.createServer((req, res) => {
  if (req.url === '/') { res.setHeader('content-type', 'text/html'); return res.end(page); }
  if (req.url === '/payload.json') { res.setHeader('content-type', 'application/json'); return res.end(JSON.stringify(payload)); }
  if (req.url.startsWith('/three/')) {
    const f = path.join(threeDir, req.url.slice('/three/'.length));
    res.setHeader('content-type', 'text/javascript');
    return res.end(fs.readFileSync(f));
  }
  res.statusCode = 404; res.end();
});
await new Promise(r => server.listen(0, r));
const browser = await chromium.launch({args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
const pg = await browser.newPage({viewport: {width: 640, height: 640}});
pg.on('console', m => console.log('[page]', m.text()));
pg.on('pageerror', e => console.log('[page error]', e.message));
await pg.goto(`http://localhost:${server.address().port}/`);
await pg.waitForFunction(() => window.ready === true, null, {timeout: 30000});
const views = (process.env.VIEWS || 'front,iso_nw,iso_se,top' + (partials.length ? ',partial' : '')).split(',');
for (const v of views) {
  const url = await pg.evaluate(([v, a]) => { window.rotorAngle = a; return window.renderView(v); }, [v, Number(process.env.ROTOR_ANGLE || 0)]);
  const out = `${outPrefix}-${v}.png`;
  fs.mkdirSync(path.dirname(out), {recursive: true});
  fs.writeFileSync(out, Buffer.from(url.split(',')[1], 'base64'));
  console.log('wrote', out);
}
await browser.close();
server.close();
