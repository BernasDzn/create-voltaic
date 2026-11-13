// Renders Java block/item models to PNGs with headless Chromium + three.js.
// Usage: node art/tools/render/render.mjs <path-to-three/build> <jobs.json>
// jobs.json: [{ "out": "art/renders/x.png", "size": 512, "parts": [{ "url": "/assets/voltaic/models/block/x.json" }],
//              "view": { "pos": [..], "target": [..] } | { "ortho": 10 }, "blockOutline": true }]
// part options: "offset": [px,px,px] places a copy in a neighbour block, "hide": [element names].
// "grid": [[bx,by,bz], ...] draws one outline per block instead of blockOutline.
// "rotateX" / "rotateY" / "rotateZ" (deg) with "pivot": [px,px,px] pose a partial. URLs under /art/ load
// preview-only models from the repo's art/ folder (e.g. a fluid volume for a tank render).
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const { chromium } = require(process.env.PLAYWRIGHT || 'playwright');
const [threeDir, jobsFile] = process.argv.slice(2);
const repo = path.resolve(path.dirname(new URL(import.meta.url).pathname), '../../..');
const resources = path.join(repo, 'mod/src/main/resources');

const server = http.createServer((req, res) => {
  const u = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  let file;
  if (u === '/') file = path.join(repo, 'art/tools/render/render.html');
  else if (u.startsWith('/three/')) file = path.join(threeDir, u.slice(7));
  else if (u.startsWith('/art/')) file = path.join(repo, u.slice(1));  // preview-only models kept under art/
  else file = path.join(resources, u);
  fs.readFile(file, (err, data) => {
    if (err) { res.writeHead(404); res.end(); return; }
    const type = file.endsWith('.js') ? 'text/javascript' : file.endsWith('.png') ? 'image/png'
      : file.endsWith('.json') ? 'application/json' : 'text/html';
    res.writeHead(200, { 'content-type': type }); res.end(data);
  });
}).listen(0);
const port = server.address().port;

const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage({ deviceScaleFactor: 1 });
page.on('console', m => console.log('[page]', m.text()));
page.on('pageerror', e => console.log('[pageerror]', e.message));
await page.goto(`http://localhost:${port}/`);
await page.waitForFunction('window.ready === true');
for (const job of JSON.parse(fs.readFileSync(jobsFile, 'utf8'))) {
  job.size ||= 512;
  await page.setViewportSize({ width: job.size, height: job.size });
  await page.evaluate(spec => window.render(spec), job);
  const out = path.isAbsolute(job.out) ? job.out : path.join(repo, job.out);
  fs.mkdirSync(path.dirname(out), { recursive: true });
  await page.locator('canvas').screenshot({ path: out });
  console.log('wrote', job.out);
}
await browser.close();
server.close();
