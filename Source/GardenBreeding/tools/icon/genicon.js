// Draws the mod icon (assets/ak_garden/icon.png): a terracotta pot with a red and a yellow parent flower on the sides
// and their new two-tone child (red heart, yellow tips) blooming tall in the middle, with a sparkle.
// 32x32 pixel art scaled up to 128x128 without smoothing. No libraries needed (writes the PNG itself).
// Usage (in Source/GardenBreeding): node tools/icon/genicon.js
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const OUT = path.resolve(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'ak_garden', 'icon.png');
const N = 32;
const SCALE = 4;
const px = Array.from({ length: N }, () => Array(N).fill(null));
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const C = {
  outline: hex('#2B1D12'),
  stem: hex('#4E9A3A'), stemDark: hex('#357027'), leaf: hex('#6CC24A'), leafLight: hex('#96DE6C'), leafDark: hex('#3F8A30'),
  red: hex('#E0413B'), redLight: hex('#F2736A'), redDark: hex('#A82A27'),
  yellow: hex('#F7CB3B'), yellowLight: hex('#FFE88A'), yellowDark: hex('#C99A1C'),
  orange: hex('#EE7A2E'),
  heart: hex('#8A4A1C'), heartLight: hex('#C07A2C'),
  pot: hex('#C1653A'), potLight: hex('#DB8556'), potDark: hex('#94472A'), soil: hex('#5A3A22'),
  spark: hex('#FFFFFF'), sparkDim: hex('#FFD84A'),
};
const set = (x, y, c) => { if (x >= 0 && y >= 0 && x < N && y < N) px[y][x] = c; };
const rect = (x0, y0, x1, y1, c) => { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) set(x, y, c); };
const disc = (cx, cy, r, color) => {
  for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
    if (d <= r) set(x, y, typeof color === 'function' ? color(x + 0.5 - cx, y + 0.5 - cy, d) : color);
  }
};

// ---- stems and leaves (drawn first so the flowers and the pot sit on top)
rect(15, 9, 16, 22, C.stem); rect(16, 9, 16, 22, C.stemDark);
const curve = (pts, c) => pts.forEach(([x, y]) => set(x, y, c));
curve([[14, 20], [13, 19], [12, 18], [11, 17], [10, 16], [9, 15], [9, 14]], C.stem);
curve([[13, 20], [12, 19], [11, 18], [10, 17], [9, 16], [8, 15]], C.stemDark);
curve([[17, 20], [18, 19], [19, 18], [20, 17], [21, 16], [22, 15], [22, 14]], C.stem);
curve([[18, 20], [19, 19], [20, 18], [21, 17], [22, 16], [23, 15]], C.stemDark);
// leaves on the middle stem
const leaf = (cells) => cells.forEach(([x, y, k]) => set(x, y, k === 2 ? C.leafLight : k === 0 ? C.leafDark : C.leaf));
leaf([[12, 13, 1], [13, 13, 2], [14, 13, 1], [11, 12, 1], [12, 12, 2], [13, 14, 0], [14, 14, 0], [10, 12, 1]]);
leaf([[17, 16, 1], [18, 16, 2], [19, 16, 1], [20, 15, 1], [19, 15, 2], [21, 15, 1], [18, 17, 0], [19, 17, 0]]);

// ---- parent flowers: red on the left, yellow on the right (four round petals each)
const smallFlower = (cx, cy, base, light, dark) => {
  for (const [dx, dy] of [[0, -1.9], [1.9, 0], [0, 1.9], [-1.9, 0]]) {
    disc(cx + dx, cy + dy, 1.9, (x, y) => (x + dx * 0 + y < -1.2 ? light : x + y > 1.4 ? dark : base));
  }
  disc(cx, cy, 1.2, C.heart);
  set(Math.floor(cx - 0.5), Math.floor(cy - 0.5), C.heartLight);
};
smallFlower(8.5, 12.5, C.red, C.redLight, C.redDark);
smallFlower(23.5, 12.5, C.yellow, C.yellowLight, C.yellowDark);

// ---- the new flower: five petals, red at the heart fading through orange to yellow tips
const fcx = 16, fcy = 7.5;
for (let i = 0; i < 5; i++) {
  const a = -Math.PI / 2 + (i * 2 * Math.PI) / 5;
  const px0 = fcx + Math.cos(a) * 3.3, py0 = fcy + Math.sin(a) * 3.3;
  disc(px0, py0, 2.7, (x, y) => {
    const gx = x + px0 - fcx, gy = y + py0 - fcy;
    const d = Math.hypot(gx, gy);
    if (x + y < -2.2) return d > 4.6 ? C.yellowLight : C.redLight;
    if (d > 4.6) return C.yellow;
    if (d > 3.4) return C.orange;
    return x + y > 1.8 ? C.redDark : C.red;
  });
}
// thin darker lines between the petals so each one reads on its own
for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
  const dx = x + 0.5 - fcx, dy = y + 0.5 - fcy, d = Math.hypot(dx, dy);
  if (d < 2.2 || d > 5.4 || !px[y][x]) continue;
  const step = (2 * Math.PI) / 5;
  const t = ((Math.atan2(dy, dx) + Math.PI / 2 - step / 2) % step + step) % step;
  if (Math.min(t, step - t) * d < 0.5) set(x, y, d > 4.6 ? C.yellowDark : C.redDark);
}
disc(fcx, fcy, 1.8, C.heart);
set(15, 6, C.heartLight); set(16, 6, C.heartLight); set(15, 7, C.heartLight);

// ---- pot: rim, body narrowing to the base, soil
rect(8, 21, 23, 23, C.pot); rect(8, 21, 23, 21, C.potLight); rect(8, 23, 23, 23, C.potDark);
rect(9, 21, 22, 21, C.soil);
for (let y = 24; y <= 29; y++) {
  const inset = Math.floor((y - 24) / 3);
  rect(9 + inset, y, 22 - inset, y, C.pot);
  set(10 + inset, y, C.potLight); set(11 + inset, y, C.potLight);
  set(21 - inset, y, C.potDark); set(22 - inset, y, C.potDark);
}

// ---- outline: every empty pixel next to a drawn one (4 neighbours) becomes the outline colour
const filled = px.map(row => row.map(c => c !== null));
for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
  if (filled[y][x]) continue;
  const near = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dy]) => filled[y + dy]?.[x + dx]);
  if (near) px[y][x] = C.outline;
}

// ---- sparkle (after the outline so it floats free): "a flower nobody has seen yet"
const sparkle = (x, y) => { set(x, y, C.spark); for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) set(x + dx, y + dy, C.sparkDim); };
sparkle(26, 4);
set(5, 5, C.sparkDim);
set(27, 19, C.sparkDim);

// ---- PNG
const S = N * SCALE;
const raw = Buffer.alloc(S * (S * 4 + 1));
for (let y = 0; y < S; y++) {
  raw[y * (S * 4 + 1)] = 0;
  for (let x = 0; x < S; x++) {
    const c = px[Math.floor(y / SCALE)][Math.floor(x / SCALE)] || [0, 0, 0, 0];
    for (let k = 0; k < 4; k++) raw[y * (S * 4 + 1) + 1 + x * 4 + k] = c[k];
  }
}
const crcTable = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc = buf => { let c = 0xFFFFFFFF; for (const b of buf) c = crcTable[(c ^ b) & 0xFF] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
const chunk = (type, data) => {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const c = Buffer.alloc(4); c.writeUInt32BE(crc(td));
  return Buffer.concat([len, td, c]);
};
const ihdr = Buffer.alloc(13);
ihdr.writeUInt32BE(S, 0); ihdr.writeUInt32BE(S, 4); ihdr[8] = 8; ihdr[9] = 6;
const png = Buffer.concat([Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]), chunk('IHDR', ihdr),
  chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
fs.writeFileSync(OUT, png);
console.log('wrote', OUT, S + 'x' + S);
