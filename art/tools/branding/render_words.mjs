// Renders the wordmark's lines as solid block letters in perspective, one transparent PNG per line, for compose.py.
// Every line shares one camera, so the lines stack without any adjusting.
//
//   THREE=/path/to/three/build/three.module.js node render_words.mjs <words.json> <out_dir> [width] [height]
//
// words.json: { "lines": [ { "name", "text", "scale", "y", "tilt" (degrees, + leans the top back), "depth",
//                            "style", "gap", "kern": { "<pair>": cells }, "glyphStyles": { "<char>": style } } ], "styles": { ... } }
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
const { chromium } = createRequire(import.meta.url)(process.env.PLAYWRIGHT || 'playwright');
const [wordsFile, outDir, w, h] = process.argv.slice(2);
const HERE = path.dirname(new URL(import.meta.url).pathname);
fs.mkdirSync(outDir, { recursive: true });
// letters.txt: a line with the character, then its ten rows ('#' solid, '+' solid with the glowing inlay)
const FONT = {};
for (const b of fs.readFileSync(path.join(HERE, 'letters.txt'), 'utf8').split(/\n\n+/)) {
  const [k, ...rows] = b.split('\n').filter((r) => r.length && !r.startsWith('//')); if (k) FONT[k] = rows.map((r) => [...r].map((c) => c === '.' ? 0 : c === '+' ? 2 : 1));
}

const page_js = () => {
  const T = window.THREE, PX = 24;           // texture pixels per letter cell
  const hex = (c) => [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16));
  const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
  const css = (c) => `rgb(${c.map((v) => Math.round(Math.max(0, Math.min(255, v)))).join()})`;
  const grad = (stops, t) => { const n = stops.length - 1, k = Math.min(n - 1, Math.floor(t * n)); return mix(hex(stops[k]), hex(stops[k + 1]), t * n - k); };
  let seed = 7; const rnd = () => (seed = (seed * 48271) % 2147483647) / 2147483647;

  function face(rows, st) {
    const H = rows.length, W = rows[0].length, c = document.createElement('canvas'); c.width = W * PX; c.height = H * PX;
    const x = c.getContext('2d'), on = (i, j) => j >= 0 && i >= 0 && j < H && i < W && rows[j][i];
    for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) if (on(i, j)) for (let k = 0; k < PX; k += 2) {
      x.fillStyle = css(grad(st.fill, (j + k / PX) / H)); x.fillRect(i * PX, j * PX + k, PX, 2); }
    x.globalCompositeOperation = 'source-atop';
    const S = c.width, B = c.height;
    if (st.shine) {                           // slanted bands of light, as on polished metal
      x.fillStyle = st.shine;
      for (const [a, b] of [[0.10, 0.26], [0.34, 0.40], [0.72, 0.92]]) { const o = B * 0.55;
        x.beginPath(); x.moveTo(a * (S + o), 0); x.lineTo(b * (S + o), 0); x.lineTo(b * (S + o) - o, B); x.lineTo(a * (S + o) - o, B); x.fill(); }
    }
    if (st.plates) {                          // seams between plates, each a dark line with a lit lower lip
      const line = (x0, y0, wd, ht) => { x.fillStyle = st.plates[0]; x.fillRect(x0, y0, wd, ht); x.fillStyle = st.plates[1];
        if (wd > ht) x.fillRect(x0, y0 + ht, wd, 4); else x.fillRect(x0 + wd, y0, 4, ht); };
      for (let j = 1; j < H; j++) if (rnd() < 0.42) {
        const y = j * PX + (rnd() < 0.5 ? 0 : PX / 2), a = Math.floor(rnd() * W * 0.6) * PX, l = (2 + Math.floor(rnd() * 3)) * PX;
        line(a, y, l, 6); if (rnd() < 0.7) line(a + (rnd() < 0.5 ? 0 : l - 6), y, 6, (1 + Math.floor(rnd() * 2)) * PX); }
    }
    if (st.flecks) for (let n = 0; n < W * 1.4; n++) { // square flecks, like sparks set in the metal
      const s = [8, 12, 12, 18][Math.floor(rnd() * 4)]; x.fillStyle = st.flecks; x.fillRect(Math.floor(rnd() * S / 6) * 6, Math.floor(rnd() * B / 6) * 6, s, s); }
    const e = st.edge || 5;                   // lit top and left edges, shaded bottom and right ones
    for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) if (on(i, j)) {
      const X = i * PX, Y = j * PX;
      if (!on(i + 1, j)) { x.fillStyle = st.lo; x.fillRect(X + PX - e, Y, e, PX); }
      if (!on(i, j + 1)) { x.fillStyle = st.lo; x.fillRect(X, Y + PX - e, PX, e); }
      if (!on(i - 1, j)) { x.fillStyle = st.hi; x.fillRect(X, Y, e, PX); }
      if (!on(i, j - 1)) { x.fillStyle = st.hi; x.fillRect(X, Y, PX, e); }
    }
    for (const [o, fill] of [[4, st.lo], [0, null]]) for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) if (rows[j][i] === 2) {
      x.fillStyle = fill || css(grad(st.inlay, j / H)); x.fillRect(i * PX - o, j * PX - o, PX + 2 * o, PX + 2 * o); }
    const t = new T.CanvasTexture(c); t.colorSpace = T.SRGBColorSpace; t.anisotropy = 8; return t;
  }
  function letter(rows, st, depth) {
    const g = new T.Group(), H = rows.length, W = rows[0].length, on = (i, j) => j >= 0 && i >= 0 && j < H && i < W && rows[j][i];
    const f = new T.Mesh(new T.PlaneGeometry(W, H), new T.MeshBasicMaterial({ map: face(rows, st), alphaTest: 0.5 })); f.position.set(W / 2, H / 2, 0); g.add(f);
    const pos = [], col = [], side = hex(st.side), deep = hex(st.deep);
    const quad = (a, b, k) => {              // from a front edge a-b back into the depth
      const P = [[...a, 0], [...b, 0], [...b, -depth], [...a, -depth]], C = [side, side, deep, deep].map((c) => c.map((v) => v / 255 * k));
      for (const i of [0, 1, 2, 0, 2, 3]) { pos.push(...P[i]); const q = new T.Color().setRGB(...C[i], T.SRGBColorSpace); col.push(q.r, q.g, q.b); } };
    for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) if (on(i, j)) {
      const y = H - j;
      if (!on(i, j + 1)) quad([i, y - 1], [i + 1, y - 1], st.bottom ?? 0.9);
      if (!on(i, j - 1)) quad([i, y], [i + 1, y], 1);
      if (!on(i - 1, j)) quad([i, y], [i, y - 1], 0.72);
      if (!on(i + 1, j)) quad([i + 1, y], [i + 1, y - 1], 0.72);
    }
    const b = new T.BufferGeometry(); b.setAttribute('position', new T.Float32BufferAttribute(pos, 3)); b.setAttribute('color', new T.Float32BufferAttribute(col, 3));
    g.add(new T.Mesh(b, new T.MeshBasicMaterial({ vertexColors: true, side: T.DoubleSide }))); return g;
  }
  let R;
  window.draw = (L, styles, FONT, w, h) => {
    if (!R) { R = new T.WebGLRenderer({ canvas: document.getElementById('c'), antialias: true, alpha: true, preserveDrawingBuffer: true }); R.setClearColor(0, 0); R.setSize(w, h, false); }
    const g = new T.Group(); let x = 0, last = ''; const gap = L.gap ?? 0.8;
    for (const ch of L.text) {
      x += (L.kern || {})[last + ch] || 0; last = ch;
      if (ch === ' ') { x += 4; continue; }
      const m = letter(FONT[ch], styles[(L.glyphStyles || {})[ch] || L.style], L.depth);
      m.position.set(x, -5 + (10 - FONT[ch].length) / 2, 0); g.add(m); x += FONT[ch][0].length + gap;
    }
    for (const m of g.children) m.position.x -= (x - gap) / 2;
    const p = new T.Group(); p.add(g); p.scale.setScalar(L.scale); p.position.y = L.y; p.rotation.x = -L.tilt * Math.PI / 180;
    const s = new T.Scene(); s.add(p);
    const cam = new T.PerspectiveCamera(38, w / h, 1, 500); cam.position.set(0, 0, 60); R.render(s, cam);
    return document.getElementById('c').toDataURL('image/png');
  };
};
const cfg = JSON.parse(fs.readFileSync(wordsFile));
const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.log('[page]', e.message));
await page.route('**/*', (r) => new URL(r.request().url()).pathname === '/three.js'
  ? r.fulfill({ contentType: 'text/javascript', body: fs.readFileSync(process.env.THREE) })
  : r.fulfill({ contentType: 'text/html', body: `<canvas id="c"></canvas><script type="module">import * as T from '/three.js'; window.THREE = T; (${page_js})();</script>` }));
await page.goto('http://render.local/');
await page.waitForFunction(() => window.draw);
for (const L of cfg.lines) {
  const out = await page.evaluate(([a, b, c, d, e]) => window.draw(a, b, c, d, e), [L, cfg.styles, FONT, Number(w || 3000), Number(h || 1500)]);
  fs.writeFileSync(path.join(outDir, L.name + '.png'), Buffer.from(out.split(',')[1], 'base64'));
}
await browser.close();
