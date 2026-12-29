// Plays an animation file the way the mod does and draws both players. Shared by the viewer and by render-animation.js.
(function (root) {
  const RAD = Math.PI / 180, PX = 0.9375 / 16; // Players are drawn a little smaller than 16 pixels per block
  const PARTS = ['body', 'head', 'chest', 'right_arm', 'left_arm', 'right_leg', 'left_leg'];
  const EASE = { linear: t => t, in: t => t ** 3, out: t => 1 - (1 - t) ** 3, smooth: t => t * t * (3 - 2 * t) };
  const smooth = t => { t = Math.min(1, Math.max(0, t)); return t * t * (3 - 2 * t); };

  // ---- Reading ----

  const key = (time, value, where) => {
    if (!Array.isArray(value) || value.length < 3 || value.length > 4 || value.slice(0, 3).some(n => typeof n !== 'number')) throw new Error(`${where}: expected [x, y, z], found ${JSON.stringify(value)}`);
    if (value[3] !== undefined && !EASE[value[3]]) throw new Error(`${where}: unknown easing "${value[3]}". Use linear, in, out or smooth`);
    return { time, value: value.slice(0, 3), ease: value[3] };
  };
  const channel = (json, where) => {
    if (json === undefined) return null;
    if (Array.isArray(json)) return [key(0, json, where)];
    const keys = Object.entries(json).map(([time, value]) => {
      if (isNaN(parseFloat(time))) throw new Error(`${where}: "${time}" isn't a time in ticks`);
      return key(parseFloat(time), value, `${where} at ${time}`);
    });
    if (!keys.length) throw new Error(`${where}: no keyframes`);
    return keys.sort((a, b) => a.time - b.time);
  };
  const side = (json, where) => {
    const out = {};
    for (const name of PARTS) {
      const part = json?.[name];
      if (part === undefined) continue;
      const split = !Array.isArray(part) && (part.rotation || part.move);
      out[name] = { rotation: channel(split ? part.rotation : part, `${where}.${name}`), move: channel(split ? part.move : undefined, `${where}.${name}`) };
    }
    return out;
  };
  const readClip = (json, loop, where) => {
    if (!(json.length > 0)) throw new Error(`${where}: "length" has to be above 0`);
    return {
      length: json.length, loop: json.loop ?? loop, exact: !!json.exact, fadeIn: json.fade_in ?? 2, fadeOut: json.fade_out ?? 4, impact: json.impact ?? 0,
      grabber: side(json.grabber, `${where}.grabber`), victim: side(json.victim, `${where}.victim`),
      position: channel(json.victim?.position, `${where}.position`), rotation: channel(json.victim?.rotation, `${where}.rotation`), hasVictim: !!json.victim,
    };
  };
  const LOOPS = ['hold', 'hover', 'fly', 'first_person_hold', 'first_person_fly'];
  function read(json) {
    const clips = {};
    if (json.grab) clips.grab = readClip(json.grab, false, 'grab');
    for (const name of LOOPS) if (json[name]) clips[name] = readClip(json[name], true, name);
    for (const [name, clip] of Object.entries(json.moves ?? {})) clips['moves/' + name] = readClip(clip, false, name);
    if (!Object.keys(clips).length) throw new Error('There are no clips in this file. Add at least "hold"');
    return clips;
  }

  // ---- Playing ----

  const slope = (keys, i, axis, loop) => { // 0 where a value turns around, so it never overshoots
    const last = keys.length - 1;
    let before, after, dt0, dt1;
    if (i > 0 && i < last) { before = keys[i - 1]; after = keys[i + 1]; dt0 = keys[i].time - before.time; dt1 = after.time - keys[i].time; }
    else if (loop && last > 1) { before = keys[last - 1]; after = keys[1]; dt0 = keys[last].time - before.time; dt1 = after.time - keys[0].time; }
    else return 0;
    const rise = keys[i].value[axis] - before.value[axis], fall = after.value[axis] - keys[i].value[axis];
    return rise * fall <= 0 ? 0 : (rise + fall) / (dt0 + dt1);
  };
  const at = (keys, time, loop) => {
    if (!keys) return [0, 0, 0];
    let next = 0;
    while (next < keys.length && keys[next].time < time) next++;
    if (next === 0) return keys[0].value;
    if (next === keys.length) return keys[next - 1].value;
    const from = keys[next - 1], to = keys[next], span = to.time - from.time, t = (time - from.time) / span;
    if (to.ease) return from.value.map((v, i) => v + (to.value[i] - v) * EASE[to.ease](t));
    const t2 = t * t, t3 = t2 * t;
    return from.value.map((a, i) => (2 * t3 - 3 * t2 + 1) * a + (t3 - 2 * t2 + t) * slope(keys, next - 1, i, loop) * span
      + (3 * t2 - 2 * t3) * to.value[i] + (t3 - t2) * slope(keys, next, i, loop) * span);
  };
  const sampleClip = (clip, ticks) => {
    const time = clip.loop ? ticks % clip.length : Math.min(Math.max(ticks, 0), clip.length);
    const limbs = tracks => Object.fromEntries(Object.entries(tracks).map(([name, t]) => [name, { rotation: at(t.rotation, time, clip.loop), move: at(t.move, time, clip.loop) }]));
    return { grabber: limbs(clip.grabber), victim: limbs(clip.victim), position: at(clip.position, time, clip.loop), rotation: at(clip.rotation, time, clip.loop) };
  };
  const lerp3 = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);

  /** The pose of both players. Moves are played on top of "hold", like in the game. */
  function sample(clips, name, ticks) {
    const clip = clips[name];
    if (!name.startsWith('moves/')) return { ...sampleClip(clip, ticks), victimShown: clip.hasVictim };
    const under = clips[name.includes('first_person_') ? 'first_person_hold' : 'hold'] ?? clips.hold;
    const pose = under ? sampleClip(under, 0) : { grabber: {}, victim: {}, position: [0, 0, 0], rotation: [0, 0, 0] };
    const move = sampleClip(clip, ticks);
    const weight = smooth(clip.fadeIn ? ticks / clip.fadeIn : 1) * (clip.fadeOut && !/charge|dive/.test(name) ? smooth((clip.length - ticks) / clip.fadeOut) : 1);
    for (const who of ['grabber', 'victim']) for (const [part, value] of Object.entries(move[who])) {
      const below = pose[who][part] ?? { rotation: [0, 0, 0], move: [0, 0, 0] };
      pose[who][part] = { rotation: lerp3(below.rotation, value.rotation, weight), move: lerp3(below.move, value.move, weight) };
    }
    for (const what of ['position', 'rotation']) pose[what] = clip.exact ? lerp3(pose[what], move[what], weight) : pose[what].map((v, i) => v + move[what][i] * weight);
    pose.victimShown = !!under && !/throw$/.test(name) || clip.hasVictim;
    return pose;
  }

  // ---- Drawing. Points are [right, up, forward] in blocks, starting from the grabber's feet ----

  const rx = ([x, y, z], a) => { const c = Math.cos(a * RAD), s = Math.sin(a * RAD); return [x, y * c - z * s, y * s + z * c]; };
  const ry = ([x, y, z], a) => { const c = Math.cos(a * RAD), s = Math.sin(a * RAD); return [x * c + z * s, y, z * c - x * s]; };
  const rz = ([x, y, z], a) => { const c = Math.cos(a * RAD), s = Math.sin(a * RAD); return [x * c - y * s, x * s + y * c, z]; };
  const limb = (p, r) => rz(ry(rx(p, r[0]), r[1]), r[2]);
  const flip = f => p => { const [x, y, z] = f([p[0], p[1], -p[2]]); return [x, y, -z]; };

  // name, joint, box from and to, in pixels
  const BOXES = [
    ['head', [0, 24, 0], [-4, 0, -4], [4, 8, 4]], ['chest', [0, 24, 0], [-4, -12, -2], [4, 0, 2]],
    ['right_arm', [5, 22, 0], [-1, -10, -2], [3, 2, 2]], ['left_arm', [-5, 22, 0], [-3, -10, -2], [1, 2, 2]],
    ['right_leg', [1.9, 12, 0], [-2, -12, -2], [2, 0, 2]], ['left_leg', [-1.9, 12, 0], [-2, -12, -2], [2, 0, 2]],
  ];
  const FACES = [[0, 2, 6, 4], [1, 3, 7, 5], [0, 1, 5, 4], [2, 3, 7, 6], [0, 1, 3, 2], [4, 5, 7, 6]];
  const LOOK = {
    grabber: { head: 0xe0ac86, chest: 0x3568c9, right_arm: 0x3f78e0, left_arm: 0x2c57ab, right_leg: 0x27407a, left_leg: 0x20356a },
    victim: { head: 0xc98f66, chest: 0xd9822b, right_arm: 0xee9a3f, left_arm: 0xbb6c1f, right_leg: 0x6b6f7a, left_leg: 0x595d68 },
  };

  function figure(limbs, place, colors) {
    const quads = [];
    for (const [name, joint, from, to] of BOXES) {
      const { rotation = [0, 0, 0], move = [0, 0, 0] } = limbs[name] ?? {};
      const put = p => place(limb(p, rotation).map((v, i) => (v + joint[i] + move[i]) * PX));
      const corners = [...Array(8)].map((_, i) => put([0, 1, 2].map(axis => (i >> axis & 1 ? to : from)[axis])));
      for (const ids of FACES) quads.push({ points: ids.map(i => corners[i]), color: colors[name] });
      if (name === 'head') for (const x of [-3, 1]) // Eyes, to see where they look
        quads.push({ points: [[x, 3, 4.05], [x + 2, 3, 4.05], [x + 2, 4.2, 4.05], [x, 4.2, 4.05]].map(put), color: 0x1d1d28, flat: true });
    }
    return quads;
  }

  /** Everything to draw for a clip at a time. Flying clips are shown leaning forward, without a floor. With telekinesis, the victim floats a few blocks away. */
  function scene(clips, name, ticks, telekinesis = false) {
    const pose = sample(clips, name, ticks), out = [], flying = /fly$/.test(name);
    if (!/fly$|hover$|dive$/.test(name)) for (let x = -3; x < 3; x++) for (let z = -3; z < 4; z++)
      out.push({ points: [[x, 0, z], [x + 1, 0, z], [x + 1, 0, z + 1], [x, 0, z + 1]], color: (x + z) & 1 ? 0x74a35a : 0x6b9852, flat: true });
    const { rotation: lean = [0, 0, 0], move = [0, 0, 0] } = pose.grabber.body ?? {};
    const body = flip(p => {
      let [x, y, z] = rz(ry(rx(p, -lean[0]), -lean[1]), lean[2]);
      [x, y, z] = [x + move[0] * PX, y + move[1] * PX, z - move[2] * PX];
      if (!flying) return [x, y, z];
      [x, y, z] = rx([x, y - 0.9, z], -80);
      return [x, y + 1.1, z];
    });
    out.push(...figure(pose.grabber, body, LOOK.grabber));
    if (pose.victimShown) {
      const [turnX, turnY, turnZ] = pose.rotation;
      const held = flip(p => { const [x, y, z] = ry(rx(rz([p[0], p[1] - 0.9, p[2]], turnZ), -turnX), 180 + turnY); return [x + pose.position[0], y + 0.9 + pose.position[1], z - pose.position[2]]; });
      out.push(...figure(pose.victim, telekinesis ? p => { const [x, y, z] = held(p); return [x, y + 0.6, z + 2.6]; } : p => body(held(p)), LOOK.victim));
    }
    return out;
  }

  /** Draws into a buffer of RGBA bytes. The camera turns around a point in front of the grabber. */
  function draw(data, width, height, list, { yaw = 90, pitch = 10, distance = 4.2, target = [0, 1, 0.4], sky = 0x20242e } = {}) {
    const depth = new Float32Array(width * height).fill(Infinity);
    for (let i = 0; i < width * height; i++) { data[i * 4] = sky >> 16; data[i * 4 + 1] = sky >> 8 & 255; data[i * 4 + 2] = sky & 255; data[i * 4 + 3] = 255; }
    const zoom = Math.min(width, height) * 1.35;
    const view = p => { // The camera looks at the target. yaw 0 is from behind the grabber, 90 from their right, 180 from the front
      const [x, y, z] = [p[0] - target[0], p[1] - target[1], p[2] - target[2]];
      const c = Math.cos(yaw * RAD), s = Math.sin(yaw * RAD), a = x * c + z * s, b = z * c - x * s;
      const cp = Math.cos(pitch * RAD), sp = Math.sin(pitch * RAD);
      return [a, y * cp + b * sp, b * cp - y * sp + distance];
    };
    for (const { points, color, flat } of list) {
      const seen = points.map(view);
      if (seen.some(p => p[2] < 0.1)) continue;
      const [a, b, c] = points, u = b.map((v, i) => v - a[i]), w = c.map((v, i) => v - a[i]);
      const n = [u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0]], size = Math.hypot(...n) || 1;
      const light = flat ? 1 : 0.62 + 0.3 * Math.abs(n[1] / size) + 0.12 * Math.abs(n[0] / size);
      const rgb = [color >> 16, color >> 8 & 255, color & 255].map(v => Math.min(255, v * light));
      const screen = seen.map(p => [width / 2 + p[0] / p[2] * zoom, height / 2 - p[1] / p[2] * zoom, 1 / p[2]]);
      for (const [i, j, k] of [[0, 1, 2], [0, 2, 3]]) triangle(data, depth, width, height, screen[i], screen[j], screen[k], rgb);
    }
  }
  function triangle(data, depth, width, height, a, b, c, rgb) {
    const area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    if (Math.abs(area) < 1e-6) return;
    const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(width - 1, Math.ceil(Math.max(a[0], b[0], c[0])));
    const y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(height - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
    for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
      const px = x + 0.5, py = y + 0.5;
      const u = ((b[0] - px) * (c[1] - py) - (b[1] - py) * (c[0] - px)) / area;
      const v = ((c[0] - px) * (a[1] - py) - (c[1] - py) * (a[0] - px)) / area, w = 1 - u - v;
      if (u < 0 || v < 0 || w < 0) continue;
      const z = 1 / (u * a[2] + v * b[2] + w * c[2]), i = y * width + x;
      if (z >= depth[i]) continue;
      depth[i] = z;
      data[i * 4] = rgb[0]; data[i * 4 + 1] = rgb[1]; data[i * 4 + 2] = rgb[2];
    }
  }

  const api = { read, scene, draw };
  if (typeof module !== 'undefined') module.exports = api; else root.GrabPose = api;
})(this);
