// Draws an animation file as a picture, without Minecraft:
//   node tools/render-animation.js <animation.json> <out.png> [clip@tick ...]
// For example: node tools/render-animation.js my_grab.json pose.png hold@0 fly@6 moves/punch@7 --yaw 90
const fs = require('fs'), zlib = require('zlib'), { read, scene, draw } = require('./animation-viewer/pose.js');

const args = process.argv.slice(2), options = {};
const telekinesis = args.includes('--telekinesis') && !!args.splice(args.indexOf('--telekinesis'), 1);
for (let i = 0; i < args.length;) args[i].startsWith('--') ? options[args.splice(i, 1)[0].slice(2)] = Number(args.splice(i, 1)[0]) : i++;
const [file, out, ...shots] = args;
if (!file || !out) { console.log('node tools/render-animation.js <animation.json> <out.png> [clip@tick ...] [--yaw 90] [--pitch 10] [--distance 4.2] [--size 320] [--telekinesis]'); process.exit(1); }

const clips = read(JSON.parse(fs.readFileSync(file, 'utf8')));
const list = shots.length ? shots : Object.keys(clips).map(name => `${name}@${clips[name].impact || (clips[name].loop ? 0 : clips[name].length / 2)}`);
const size = options.size ?? 320, columns = Math.min(options.columns ?? 5, list.length), rows = Math.ceil(list.length / columns);
const width = size * columns, height = size * rows, picture = Buffer.alloc(width * height * 4);

list.forEach((shot, index) => {
  const [name, tick] = shot.split('@');
  if (!clips[name]) throw new Error(`There is no clip called ${name}. This file has: ${Object.keys(clips).join(', ')}`);
  // Drawn twice as big and shrunk, for smooth edges
  const big = Buffer.alloc(size * size * 16);
  draw(big, size * 2, size * 2, scene(clips, name, Number(tick ?? 0), telekinesis), options);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) for (let c = 0; c < 4; c++) {
    const i = (y * 2 * size * 2 + x * 2) * 4 + c;
    picture[((Math.floor(index / columns) * size + y) * width + index % columns * size + x) * 4 + c] = (big[i] + big[i + 4] + big[i + size * 8] + big[i + size * 8 + 4]) / 4;
  }
});

const table = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ n >>> 1 : n >>> 1; return n >>> 0; });
const crc = buffer => { let c = 0xFFFFFFFF; for (const b of buffer) c = table[(c ^ b) & 255] ^ c >>> 8; return (c ^ 0xFFFFFFFF) >>> 0; };
const chunk = (type, data) => { const body = Buffer.concat([Buffer.from(type), data]), a = Buffer.alloc(4), b = Buffer.alloc(4); a.writeUInt32BE(data.length); b.writeUInt32BE(crc(body)); return Buffer.concat([a, body, b]); };
const header = Buffer.alloc(13); header.writeUInt32BE(width, 0); header.writeUInt32BE(height, 4); header[8] = 8; header[9] = 6;
const raw = Buffer.alloc((width * 4 + 1) * height);
for (let y = 0; y < height; y++) picture.copy(raw, y * (width * 4 + 1) + 1, y * width * 4, (y + 1) * width * 4);
fs.writeFileSync(out, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
console.log(out, list.join(' '));
