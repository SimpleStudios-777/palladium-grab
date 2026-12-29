// Draws the mod's textures. Run with: node tools/make-textures.js
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const out = path.join(__dirname, '../src/main/resources/assets/palladium_grab/textures');

class Image {
  constructor(w, h) { this.w = w; this.h = h; this.data = Buffer.alloc(w * h * 4); }
  set(x, y, color, alpha = 255) {
    if (x < 0 || y < 0 || x >= this.w || y >= this.h) return;
    const i = (y * this.w + x) * 4;
    this.data[i] = color >> 16 & 255; this.data[i + 1] = color >> 8 & 255; this.data[i + 2] = color & 255; this.data[i + 3] = alpha;
  }
  rect(x, y, w, h, color, alpha) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, color, alpha); }
  save(file) {
    const raw = Buffer.alloc((this.w * 4 + 1) * this.h);
    for (let y = 0; y < this.h; y++) this.data.copy(raw, y * (this.w * 4 + 1) + 1, y * this.w * 4, (y + 1) * this.w * 4);
    const chunk = (type, data) => {
      const body = Buffer.concat([Buffer.from(type), data]), length = Buffer.alloc(4), crc = Buffer.alloc(4);
      length.writeUInt32BE(data.length); crc.writeUInt32BE(crc32(body));
      return Buffer.concat([length, body, crc]);
    };
    const header = Buffer.alloc(13);
    header.writeUInt32BE(this.w, 0); header.writeUInt32BE(this.h, 4); header[8] = 8; header[9] = 6;
    file = path.join(out, file);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
  }
}
const table = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ n >>> 1 : n >>> 1; return n >>> 0; });
const crc32 = buffer => { let c = 0xFFFFFFFF; for (const b of buffer) c = table[(c ^ b) & 255] ^ c >>> 8; return (c ^ 0xFFFFFFFF) >>> 0; };
const mix = (a, b, t) => [16, 8, 0].reduce((sum, s) => sum | Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s, 0);
const light = (c, t) => mix(c, 0xFFFFFF, t), dark = (c, t) => mix(c, 0, t);

// ---- Impact flash, 5 frames ----
const frames = [[3.2, 1.6, 0], [7.6, 2.6, 0], [8, 3.2, 2.4], [8, 2.6, 4.6], [8, 1.6, 6.2]];
frames.forEach(([reach, width, hole], frame) => {
  const image = new Image(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dx = Math.abs(x - 7.5), dy = Math.abs(y - 7.5), r = Math.hypot(dx, dy);
    // Four long spikes and four short ones.
    const long = Math.min(dx, dy) < width * (1 - Math.max(dx, dy) / reach);
    const a = Math.abs(dx - dy) / Math.SQRT2, b = (dx + dy) / Math.SQRT2;
    const short = a < width * 0.8 * (1 - b / (reach * 0.85));
    if ((long || short) && r >= hole) image.set(x, y, r < reach * 0.45 && !hole ? 0xFFFFFF : light(0xE6E6E6, Math.max(0, 0.6 - r / 12)), frame === 4 ? 150 : 255);
  }
  image.save(`particle/impact_${frame}.png`);
});

// ---- Shockwave ring ----
const ring = new Image(32, 32);
for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
  const r = Math.hypot(x - 15.5, y - 15.5);
  if (r <= 15.8 && r > 14.2) ring.set(x, y, 0xFFFFFF, 255);
  else if (r <= 14.2 && r > 12.6) ring.set(x, y, 0xF0F0F0, 190);
  else if (r <= 12.6 && r > 10.4) ring.set(x, y, 0xE0E0E0, 90);
  else if (r <= 10.4 && r > 7.5) ring.set(x, y, 0xD8D8D8, 35);
}
ring.save('particle/shockwave.png');

// ---- Energy around someone held with telekinesis. Grey, so any glow color works. Repeats on all sides. ----
const energy = new Image(64, 64);
for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
  const a = x / 64 * Math.PI * 2, b = y / 64 * Math.PI * 2;
  const wave = Math.sin(2 * a + Math.sin(b * 2) * 1.7) + Math.sin(3 * b + Math.sin(a * 3) * 1.4) + 0.6 * Math.sin(5 * a - 4 * b);
  const line = Math.max(0, 1 - Math.abs(wave) * 1.5), glow = 0.16 + 0.84 * line * line;
  const shade = Math.round(Math.floor(glow * 6) / 6 * 255);
  energy.set(x, y, shade << 16 | shade << 8 | shade);
}
energy.save('entity/telekinesis.png');
