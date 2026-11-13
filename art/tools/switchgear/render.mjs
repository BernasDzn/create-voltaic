// Renders the switchgear models with render.html in headless Chromium and
// writes art/renders/*.png. Needs Playwright and three (npm i three@0.169.0);
// point THREE_DIR at the folder that holds three's package (node_modules/three).
//   THREE_DIR=/path/node_modules/three node art/tools/switchgear/render.mjs
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import {createRequire} from 'node:module';

const require = createRequire(import.meta.url);
const {chromium} = require(process.env.PLAYWRIGHT || 'playwright');
const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(here, '../../..');
const assets = path.join(root, 'mod/src/main/resources/assets');
const threeDir = process.env.THREE_DIR || path.join(root, 'node_modules/three');
const out = path.join(root, 'art/renders');
fs.mkdirSync(out, {recursive: true});

const types = {'.html': 'text/html', '.js': 'text/javascript', '.json': 'application/json', '.png': 'image/png'};
const server = http.createServer((req, res) => {
  const u = decodeURIComponent(req.url.split('?')[0]);
  let f;
  if (u === '/' || u === '/render.html') f = path.join(here, 'render.html');
  else if (u.startsWith('/assets/')) f = path.join(assets, u.slice(8));
  else if (u.startsWith('/three/')) f = path.join(threeDir, u.slice(7));
  if (!f || !fs.existsSync(f)) { res.writeHead(404); res.end(); return; }
  res.writeHead(200, {'content-type': types[path.extname(f)] || 'application/octet-stream'});
  fs.createReadStream(f).pipe(res);
});
await new Promise(r => server.listen(0, r));
const port = server.address().port;

const KS = 'voltaic:block/knife_switch', BLADE = 'voltaic:block/knife_switch/blade';
const PIVOT = [8, 4.5, 13.5];
const views = {
  nw: [-22, 26, -20],   // front-left, above (north is -z)
  ne: [38, 18, -22],    // front-right
  se: [36, 30, 40],     // back-right, above
};
const shots = [];
for (const [v, cam] of Object.entries(views)) {
  shots.push({name: `knife_switch-closed-${v}`, parts: [{model: KS}, {model: BLADE}], cam, target: [8, 4, 8]});
  shots.push({name: `fuse_box-${v}`, parts: [{model: 'voltaic:block/fuse_box'}], cam, target: [8, 8, 8]});
  shots.push({name: `fuse_box_blown-${v}`, parts: [{model: 'voltaic:block/fuse_box_blown'}], cam, target: [8, 8, 8]});
  shots.push({name: `fuse-${v}`, parts: [{model: 'voltaic:item/fuse'}], cam, target: [8, 8, 8]});
}
shots.push({name: 'knife_switch-open-nw', parts: [{model: KS}, {model: BLADE, pivot: PIVOT, axis: 'x', angle: 75}],
  cam: views.nw, target: [8, 5, 8]});
shots.push({name: 'knife_switch-open-side', parts: [{model: KS}, {model: BLADE, pivot: PIVOT, axis: 'x', angle: 75}],
  cam: [-40, 8, 8], target: [8, 6, 8], ortho: true, zoom: 11});
shots.push({name: 'knife_switch-base-only-nw', parts: [{model: KS}], cam: views.nw, target: [8, 4, 8]});
shots.push({name: 'fuse_box-front-closeup', parts: [{model: 'voltaic:block/fuse_box'}], cam: [8, 8, -26],
  target: [8, 8, 8], frame: false, ortho: true, zoom: 9});
shots.push({name: 'fuse_box_blown-front-closeup', parts: [{model: 'voltaic:block/fuse_box_blown'}], cam: [8, 8, -26],
  target: [8, 8, 8], frame: false, ortho: true, zoom: 9});
// item as it appears in the inventory (gui transform, orthographic, looking from +z like the GUI does)
shots.push({name: 'fuse-gui', parts: [{model: 'voltaic:item/fuse', display: 'gui'}], cam: [8, 8, 60],
  target: [8, 8, 8], frame: false, ortho: true, zoom: 8, bg: '#8b8b8b'});

const browser = await chromium.launch({args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
const page = await browser.newPage({viewport: {width: 512, height: 512}, deviceScaleFactor: 1});
const errors = [];
page.on('pageerror', e => errors.push(String(e)));
page.on('console', m => { if (m.type() === 'error') errors.push(m.text()); });
await page.goto(`http://localhost:${port}/render.html`);
await page.waitForFunction(() => window.ready);
const only = process.argv[2];
for (const s of shots) {
  if (only && !s.name.includes(only)) continue;
  const warnings = await page.evaluate(spec => window.renderScene(spec), s);
  await page.screenshot({path: path.join(out, s.name + '.png')});
  console.log(s.name, warnings.length ? warnings : '');
}
if (errors.length) console.log('ERRORS', errors);
await browser.close();
server.close();
