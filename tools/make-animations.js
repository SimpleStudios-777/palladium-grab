// Writes the animation files that come with Palladium Grab: node tools/make-animations.js [folder]
//
// You don't need this to make your own animations, they are plain JSON. It helps when hands have to stay on the other
// player: instead of guessing arm angles, say which spot a hand holds and it works out the angles.
//   grip: a spot on the victim's body          at: a spot in front of the grabber
// Spots are [right, up, forward] in blocks from the feet. Rotations are [x, y, z] in degrees.
const fs = require('fs'), path = require('path');
const OUT = process.argv[2] ?? path.join(__dirname, '../src/main/resources/assets/palladium_grab/palladium_grab/animations');
const D = Math.PI / 180, SHX = .293, SHY = 1.29, ARM = .586, HIPY = .703, LEG = .703, HIPX = .112;
const rnd = (n, d = 0) => { const p = 10 ** d, v = Math.round(n * p) / p; return Object.is(v, -0) ? 0 : v; };
const rotX = (v, a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [v[0], v[1] * c - v[2] * s, v[1] * s + v[2] * c]; };
const rotY = (v, a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c]; };
const rotZ = (v, a) => { const c = Math.cos(a * D), s = Math.sin(a * D); return [v[0] * c - v[1] * s, v[0] * s + v[1] * c, v[2]]; };
// Points are [right, up, forward]
const toHero = (V, p) => { // victim's own frame -> hero's body frame
  let v = [p[0], p[1] - .9, -p[2]];
  v = rotY(rotX(rotZ(v, V.rot[2]), -V.rot[0]), 180 + V.rot[1]);
  return [v[0] + V.pos[0], v[1] + .9 + V.pos[1], -v[2] + V.pos[2]];
};
const toVictim = (V, p) => {
  let v = [p[0] - V.pos[0], p[1] - .9 - V.pos[1], -(p[2] - V.pos[2])];
  v = rotZ(rotX(rotY(v, -180 - V.rot[1]), V.rot[0]), -V.rot[2]);
  return [v[0], v[1] + .9, -v[2]];
};
const aim = (from, to) => { const r = to[0] - from[0], u = to[1] - from[1], f = to[2] - from[2], h = Math.hypot(r, f); return [rnd(-Math.atan2(h, -u) / D), rnd(Math.atan2(r, f) / D), 0]; };
const armTo = (side, p) => aim([side * SHX, SHY, 0], p);
const hand = (side, rot, len = ARM) => { // where a hand is for a rotation
  const h = Math.sin(-rot[0] * D), y = -Math.cos(rot[0] * D);
  return [side * SHX + h * Math.sin(rot[1] * D) * len, SHY + y * len, h * Math.cos(rot[1] * D) * len];
};
// Puts the middle of the victim somewhere in the world, for a hero leaning forward by `lean`, turned right by `turn`
const place = (mid, rot, lean = 0) => {
  const c = Math.cos(lean * D), s = Math.sin(lean * D), [r, u, f] = mid;
  return { pos: [r, u * c + f * s - .9, -u * s + f * c], rot: [rot[0] + lean, rot[1], rot[2]] };
};
const R3 = a => a.map(n => rnd(n, 3)), R0 = a => a.map(n => typeof n === 'string' ? n : rnd(n, 1));

// Builds tracks from a list of full keyframes: {t, V, right, left, vr, vl, ease, ...bones}
const clip = (length, opts, keys) => {
  const g = {}, v = {}, put = (o, name, t, val, ease) => { if (val) (o[name] ??= {})[t] = ease ? [...val, ease] : val; };
  for (const k of keys) {
    const { t, V, e } = k;
    put(g, 'body', t, k.body, e); put(g, 'head', t, k.head, e); put(g, 'chest', t, k.chest, e);
    put(g, 'right_arm', t, Array.isArray(k.right) ? k.right : k.right?.grip ? armTo(1, toHero(V, k.right.grip)) : k.right?.at ? armTo(1, k.right.at) : null, e);
    put(g, 'left_arm', t, Array.isArray(k.left) ? k.left : k.left?.grip ? armTo(-1, toHero(V, k.left.grip)) : k.left?.at ? armTo(-1, k.left.at) : null, e);
    put(g, 'right_leg', t, k.rleg, e); put(g, 'left_leg', t, k.lleg, e);
    if (V) { put(v, 'position', t, R3(V.pos), e); put(v, 'rotation', t, R0(V.rot), e); }
    put(v, 'head', t, k.vhead, e);
    put(v, 'right_arm', t, Array.isArray(k.vr) ? k.vr : k.vr?.at ? armTo(1, toVictim(V, k.vr.at)) : null, e);
    put(v, 'left_arm', t, Array.isArray(k.vl) ? k.vl : k.vl?.at ? armTo(-1, toVictim(V, k.vl.at)) : null, e);
    put(v, 'right_leg', t, k.vrleg, e); put(v, 'left_leg', t, k.vlleg, e);
  }
  const flat = o => { const r = {}; for (const [n, ks] of Object.entries(o)) { const vals = Object.values(ks).map(x => JSON.stringify(x)); r[n] = vals.every(x => x === vals[0]) && typeof Object.values(ks)[0][3] !== 'string' ? Object.values(ks)[0] : ks; } return r; };
  const c = { length, ...opts };
  if (Object.keys(g).length) c.grabber = flat(g);
  if (Object.keys(v).length) c.victim = flat(v);
  return c;
};
const show = (x, ind = '') => {
  if (Array.isArray(x)) return '[' + x.map(n => JSON.stringify(n)).join(', ') + ']';
  if (typeof x !== 'object') return JSON.stringify(x);
  const es = Object.entries(x);
  if (es.every(([k, v]) => /^\d/.test(k))) return '{ ' + es.map(([k, v]) => `"${k}": ${show(v)}`).join(', ') + ' }';
  return '{\n' + es.map(([k, v]) => `${ind}  "${k}": ${show(v, ind + '  ')}`).join(',\n') + `\n${ind}}`;
};
const save = (name, a) => { const t = show(a) + '\n'; JSON.parse(t); fs.writeFileSync(`${OUT}/${name}.json`, t); };
const mirrorTime = (n, f) => Array.from({ length: n + 1 }, (_, i) => f(i % n, i));
const sin = (i, n, ph = 0) => Math.sin((i / n + ph) * 2 * Math.PI);

// Kicking legs: calm for half of the loop, then a burst
const kicks = (amp, i) => { // i in 0..8 over 80 ticks
  const a = [0, 8, 2, 14, -6, 30, -22, 24, 0][i], b = [4, -4, 8, -8, 16, -26, 28, -14, 4][i];
  return [[rnd(a * amp), 0, 4], [rnd(b * amp), 0, -4]];
};

// ==== Two-hand carry ====
{
  // Fists on the shirt, thumbs up. The victim holds on to the wrists.
  const grips = V => ({ right: { grip: [-.12, 1.17, .15] }, left: { grip: [.12, 1.17, .15] } });
  const wrists = V => { const r = hand(1, armTo(1, toHero(V, [-.12, 1.17, .15])), .47), l = hand(-1, armTo(-1, toHero(V, [.12, 1.17, .15])), .47); return { vr: { at: [l[0] - .03, l[1] + .06, l[2]] }, vl: { at: [r[0] + .03, r[1] + .06, r[2]] } }; };
  const both = V => ({ V, ...grips(V), ...wrists(V) });
  const loop = (n, step, base, rot, bob, swayA, amp, extra = () => ({})) => mirrorTime(n, (i, j) => {
    const V = { pos: [base[0], base[1] + bob * sin(i, n), base[2] + bob * .4 * sin(i, n, .25)], rot: [rot[0] + 2 * sin(i, n, .1), rot[1] + 3 * sin(i, n, .3), rot[2] + swayA * sin(i, n, .55)] };
    const [vrleg, vlleg] = kicks(amp, i % 8);
    return { t: j * step, ...both(V), vrleg, vlleg, ...extra(i, V) };
  });
  const H = { pos: [0, .34, .73], rot: [-7, 0, 0] };
  const lifted = both(H);
  const over = { pos: [0, 1.28, .02], rot: [84, 0, 0] };
  const heldUp = V => ({ V, right: { grip: [-.2, 1.2, .1] }, left: { grip: [.2, 1.2, .1] }, vr: [-150, 0, 25], vl: [-140, 0, -25] });
  const slamKeys = f => [
    { t: 0, body: [0, 0, 0], ...both(H), vrleg: [10, 0, 5], vlleg: [-10, 0, -5] },
    { t: 5, body: [-12, 0, 0], ...heldUp({ pos: [0, 1.0, .16], rot: [58, 0, 0] }), vrleg: [-20, 0, 10], vlleg: [-45, 0, -10], rleg: [-14, 0, 2], lleg: [12, 0, -2] },
    { t: 6.5, body: [-6, 0, 0], ...heldUp({ pos: [0, .86, .42], rot: [30, 0, 0] }), vrleg: [10, 0, 10], vlleg: [-10, 0, -10], rleg: [-22, 0, 2], lleg: [16, 0, -2] },
    (V => ({ t: 9, body: [38, 0, 0], ...grips(V), V, vr: [-105, 0, 60], vl: [-105, 0, -60], vhead: [20, 0, 0], vrleg: [-50, 0, 14], vlleg: [-42, 0, -14], rleg: [-62, 0, 2], lleg: [8, 0, -2], e: 'in' }))(place([0, .2, 1.12], [-92, 0, 0], 38)),
    (V => ({ t: 11, body: [40, 0, 0], ...grips(V), V, vr: [-40, 0, 75], vl: [-40, 0, -75], vhead: [-6, 0, 0], vrleg: [-14, 0, 14], vlleg: [-10, 0, -14], rleg: [-64, 0, 2], lleg: [10, 0, -2] }))(place([0, .2, 1.12], [-90, 0, 0], 40)),
    (V => ({ t: 20, body: [0, 0, 0], right: [-30, 0, 6], left: [-30, 0, -6], V, vr: [-20, 0, 70], vl: [-20, 0, -70], vhead: [0, 0, 0], vrleg: [0, 0, 12], vlleg: [0, 0, -12], rleg: [0, 0, 0], lleg: [0, 0, 0] }))(place([0, .2, 1.12], [-90, 0, 0], 0)),
  ];
  const chargeKeys = [
    { t: 0, body: [0, 0, 0], ...both(H), vrleg: [5, 0, 5], vlleg: [-5, 0, -5] },
    { t: 10, body: [-5, 0, 0], ...heldUp({ pos: [0, .82, .4], rot: [38, 0, 0] }), vrleg: [-25, 0, 8], vlleg: [10, 0, -8], rleg: [-6, 0, 3], lleg: [8, 0, -3] },
    { t: 20, body: [-12, 0, 0], ...heldUp(over), vrleg: [12, 0, 12], vlleg: [-20, 0, -12], rleg: [-16, 0, 4], lleg: [16, 0, -4] },
  ];
  const throwKeys = [
    { t: 0, body: [-10, 0, 0], right: [-150, -8, 0], left: [-150, 8, 0], rleg: [-20, 0, 3], lleg: [16, 0, -3] },
    { t: 3, body: [24, 0, 0], right: [-74, -4, 0, ], left: [-74, 4, 0], rleg: [-40, 0, 3], lleg: [26, 0, -3], e: 'out' },
    { t: 7, body: [20, 0, 0], right: [-62, 0, 4], left: [-62, 0, -4], rleg: [-34, 0, 3], lleg: [20, 0, -3] },
    { t: 13, body: [0, 0, 0], right: [-15, 0, 4], left: [-15, 0, -4], rleg: [0, 0, 0], lleg: [0, 0, 0] },
  ];
  const diveKeys = (() => { // Head first, victim underneath
    const V = place([0, -.42, 1.25], [-84, 0, 0], 78);
    return [
      { t: 0, body: [0, 0, 0], ...both(H), vrleg: [10, 0, 5], vlleg: [-10, 0, -5], rleg: [0, 0, 2], lleg: [0, 0, -2] },
      { t: 3, body: [-14, 0, 0], ...heldUp({ pos: [0, .7, .5], rot: [20, 0, 0] }), vrleg: [10, 0, 5], vlleg: [-20, 0, -5], rleg: [-30, 0, 2], lleg: [-14, 0, -2] },
      { t: 8, body: [78, 0, 0], V, ...grips(V), vr: [-150, 0, 30], vl: [-140, 0, -34], vhead: [15, 0, 0], vrleg: [-40, 0, 10], vlleg: [-60, 0, -10], rleg: [6, 0, 2], lleg: [18, 0, -2] },
      { t: 14, body: [80, 0, 0], V, ...grips(V), vr: [-140, 0, 36], vl: [-150, 0, -30], vhead: [15, 0, 0], vrleg: [-60, 0, 10], vlleg: [-42, 0, -10], rleg: [12, 0, 2], lleg: [8, 0, -2] },
    ];
  })();
  // First person: lower and closer to the edge of the screen, leaning back so their face is visible
  const F = { pos: [0, -.27, .6], rot: [-27, 0, 0] };
  const fpWrists = V => ({ V, ...grips(V), vr: { at: [-.16, 1.0, .42] }, vl: { at: [.16, 1.0, .42] } });
  const fp = (n, step, base, rot, amp) => mirrorTime(n, (i, j) => {
    const V = { pos: [base[0], base[1] + .02 * sin(i, n), base[2]], rot: [rot[0] + 2 * sin(i, n, .1), 3 * sin(i, n, .3), 2 * sin(i, n, .55)] };
    const [vrleg, vlleg] = kicks(amp, i % 8);
    return { t: j * step, ...fpWrists(V), vrleg, vlleg };
  });
  save('two_hand', {
    grab: clip(9, {}, [
      { t: 0, body: [0, 0, 0], right: [-35, 8, 16], left: [-35, -8, -16], V: { pos: [0, 0, .72], rot: [0, 0, 0] }, vr: [0, 0, 6], vl: [0, 0, -6], vrleg: [0, 0, 0], vlleg: [0, 0, 0] },
      { t: 3, body: [10, 0, 0], right: [-84, 22, 8], left: [-84, -22, -8], V: { pos: [0, 0, .74], rot: [0, 0, 0] }, vr: [-30, 0, 34], vl: [-30, 0, -34], vrleg: [0, 0, 2], vlleg: [0, 0, -2] },
      { t: 5, body: [4, 0, 0], ...grips(), V: { pos: [0, .04, .72], rot: [8, 0, 0] }, vr: [-50, -10, 30], vl: [-50, 10, -30], vrleg: [18, 0, 4], vlleg: [26, 0, -4] },
      { t: 9, body: [-5, 0, 0], ...both({ pos: [0, .42, .7], rot: [-10, 0, 0] }), vrleg: [-14, 0, 5], vlleg: [16, 0, -5] },
    ]),
    hold: clip(80, {}, loop(8, 10, H.pos, H.rot, .015, 2, .8)),
    hover: clip(80, {}, loop(8, 10, [0, .36, .72], [-3, 0, 0], .03, 4, 1.15)),
    fly: clip(24, {}, mirrorTime(4, (i, j) => {
      const V = { pos: [0, .6 + .012 * sin(i, 4), .66], rot: [8 + 2 * sin(i, 4, .2), 0, 1.5 * sin(i, 4, .4)] };
      return { t: j * 6, ...both(V), rleg: [rnd(6 + 3 * sin(i, 4)), 0, 3], lleg: [rnd(13 - 3 * sin(i, 4)), 0, -3], vrleg: [rnd(16 + 9 * sin(i, 4)), 0, 5], vlleg: [rnd(20 - 9 * sin(i, 4)), 0, -5] };
    })),
    first_person_hold: clip(80, {}, fp(8, 10, F.pos, F.rot, .8)),
    first_person_fly: clip(80, {}, fp(8, 10, [0, -.32, .56], [-30, 0, 0], .5)),
    moves: {
      charge: clip(20, { exact: true, fade_in: 3 }, chargeKeys),
      throw: clip(13, { fade_in: 1.5, fade_out: 6 }, throwKeys),
      slam: clip(20, { exact: true, impact: 9, fade_in: 2, fade_out: 7 }, slamKeys()),
      dive: clip(14, { exact: true, fade_in: 2 }, diveKeys),
      first_person_charge: clip(20, { exact: true, fade_in: 3 }, [
        { t: 0, ...fpWrists(F) },
        { t: 20, ...fpWrists({ pos: [0, -.08, .66], rot: [-10, 0, 0] }), vrleg: [-30, 0, 8], vlleg: [-10, 0, -8] },
      ]),
      first_person_throw: clip(12, { fade_in: 1, fade_out: 6 }, [
        { t: 0, right: [-100, -8, 0], left: [-100, 8, 0] },
        { t: 2, right: [-86, -4, 0], left: [-86, 4, 0], e: 'out' },
        { t: 5, right: [-84, -2, 0], left: [-84, 2, 0] },
        { t: 12, right: [-10, 0, 0], left: [-10, 0, 0] },
      ]),
      first_person_slam: clip(20, { exact: true, impact: 9, fade_in: 2, fade_out: 7 }, [
        { t: 0, ...fpWrists(F) },
        { t: 5, ...fpWrists({ pos: [0, .42, .5], rot: [14, 0, 0] }), vrleg: [-20, 0, 8], vlleg: [-40, 0, -8] },
        { t: 9, V: { pos: [0, -.75, 1.35], rot: [-84, 0, 0] }, right: [-50, -8, 0], left: [-50, 8, 0], vr: [-105, 0, 60], vl: [-105, 0, -60], vrleg: [-45, 0, 14], vlleg: [-38, 0, -14], e: 'in' },
        { t: 20, V: { pos: [0, -.75, 1.4], rot: [-86, 0, 0] }, right: [-12, 0, 0], left: [-12, 0, 0], vr: [-20, 0, 70], vl: [-20, 0, -70], vrleg: [0, 0, 12], vlleg: [0, 0, -12] },
      ]),
      first_person_dive: clip(10, { exact: true, fade_in: 2 }, [
        { t: 0, ...fpWrists(F) },
        { t: 7, ...fpWrists({ pos: [0, -.5, .7], rot: [-58, 0, 0] }), vrleg: [-40, 0, 10], vlleg: [-60, 0, -10] },
      ]),
    },
  });
}

// ==== One-hand grab ====
{
  const neck = { grip: [0, 1.33, .1] };
  // Both of the victim's hands pull at the arm that holds them
  const pull = V => { const w = hand(-1, armTo(-1, toHero(V, [0, 1.33, .1])), .44); return { vr: { at: [w[0] + .06, w[1] - .02, w[2]] }, vl: { at: [w[0] - .06, w[1] - .02, w[2]] } }; };
  const held = V => ({ V, left: neck, ...pull(V) });
  const loop = (n, step, base, rot, bob, swayA, amp) => mirrorTime(n, (i, j) => {
    const V = { pos: [base[0], base[1] + bob * sin(i, n), base[2]], rot: [rot[0] + 2 * sin(i, n, .1), rot[1] + 4 * sin(i, n, .3), rot[2] + swayA * sin(i, n, .55)] };
    const [vrleg, vlleg] = kicks(amp, i % 8);
    return { t: j * step, ...held(V), vrleg, vlleg };
  });
  const H = { pos: [-.13, .26, .65], rot: [-8, 0, 0] };
  const F = { pos: [-.2, -.16, .66], rot: [-14, 0, 0] };
  const jolt = (x, y, z, f, u = 0) => ({ pos: [0, u, f], rot: [x, y, z] });
  const none = jolt(0, 0, 0, 0);
  save('one_hand', {
    grab: clip(8, {}, [
      { t: 0, body: [0, 0, 0], left: [-30, 0, -8], V: { pos: [-.05, 0, .7], rot: [0, 0, 0] }, vr: [0, 0, 6], vl: [0, 0, -6], vrleg: [0, 0, 0], vlleg: [0, 0, 0] },
      { t: 3, body: [8, 14, 0], left: neck, V: { pos: [-.08, 0, .68], rot: [-6, 0, 0] }, vr: [-40, 0, 30], vl: [-40, 0, -30], vrleg: [-6, 0, 2], vlleg: [-10, 0, -2] },
      { t: 8, body: [-4, 0, 0], ...held({ pos: [-.13, .3, .58], rot: [-8, 0, 0] }), vrleg: [-16, 0, 5], vlleg: [14, 0, -5] },
    ]),
    hold: clip(80, {}, loop(8, 10, H.pos, H.rot, .012, 2.5, .95)),
    hover: clip(80, {}, loop(8, 10, [-.13, .28, .65], [-5, 0, 0], .025, 4.5, 1.2)),
    fly: clip(24, {}, mirrorTime(4, (i, j) => {
      const V = { pos: [-.12, .5 + .015 * sin(i, 4), .54], rot: [14 + 2 * sin(i, 4, .2), 0, 2 * sin(i, 4, .4)] };
      return { t: j * 6, ...held(V), right: [rnd(12 + 3 * sin(i, 4)), 0, 8], rleg: [rnd(6 + 3 * sin(i, 4)), 0, 3], lleg: [rnd(13 - 3 * sin(i, 4)), 0, -3], vrleg: [rnd(18 + 10 * sin(i, 4)), 0, 5], vlleg: [rnd(22 - 10 * sin(i, 4)), 0, -5] };
    })),
    first_person_hold: clip(80, {}, loop(8, 10, F.pos, F.rot, .015, 2, .9)),
    first_person_fly: clip(80, {}, loop(8, 10, [-.2, -.22, .62], [-24, 0, 0], .015, 2, .5)),
    moves: {
      // Straight right to the face
      punch: clip(15, { impact: 7, fade_in: 2, fade_out: 5 }, [
        { t: 0, body: [0, 0, 0], right: [0, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none },
        { t: 4.5, body: [-6, 28, 0], right: [46, 20, 24], rleg: [16, 0, 3], lleg: [-16, 0, -3], V: none },
        { t: 7, body: [10, -24, 0], right: [-104, -10, 0], rleg: [-14, 0, 3], lleg: [16, 0, -3], V: none, vhead: [6, 0, 0], e: 'in' },
        { t: 8.5, body: [11, -26, 0], right: [-104, -8, 0], rleg: [-14, 0, 3], lleg: [16, 0, -3], V: jolt(-11, 8, 5, .04), vhead: [-34, 22, 8], e: 'out' },
        { t: 15, body: [0, 0, 0], right: [-12, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      // Swings in from the side
      hook: clip(15, { impact: 7, fade_in: 2, fade_out: 5 }, [
        { t: 0, body: [0, 0, 0], right: [0, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none },
        { t: 4.5, body: [0, 36, 0], right: [-62, 74, 18], rleg: [14, 0, 3], lleg: [-12, 0, -3], V: none },
        { t: 7, body: [6, -22, 0], right: [-100, -6, 0], rleg: [-10, 0, 3], lleg: [14, 0, -3], V: none, vhead: [0, 0, 0], e: 'in' },
        { t: 9, body: [8, -38, 0], right: [-98, -34, 0], rleg: [-10, 0, 3], lleg: [16, 0, -3], V: jolt(-6, 26, -14, .02), vhead: [-6, 48, -14], e: 'out' },
        { t: 15, body: [0, 0, 0], right: [-12, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      // From the hip up into the chin
      uppercut: clip(18, { impact: 9, fade_in: 2, fade_out: 6 }, [
        { t: 0, body: [0, 0, 0], right: [0, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none },
        { t: 6, body: [16, 30, 8], right: [38, 0, 14], rleg: [10, 0, 4], lleg: [-26, 0, -4], V: jolt(4, 0, 0, 0, -.06) },
        { t: 9, body: [-4, -14, -4], right: [-128, -12, 0], rleg: [-8, 0, 3], lleg: [10, 0, -3], V: jolt(0, 0, 0, 0, .04), vhead: [10, 0, 0], e: 'in' },
        { t: 11, body: [-12, -20, -4], right: [-168, -8, 0], left: [-40, -10, -20], rleg: [-12, 0, 3], lleg: [14, 0, -3], V: jolt(-34, 0, 0, .1, .2), vhead: [-48, 0, 0], e: 'out' },
        { t: 18, body: [0, 0, 0], right: [-20, 0, 6], left: [-10, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      // Winds up to the left and throws them off
      charge: clip(20, { exact: true, fade_in: 3 }, [
        { t: 0, body: [0, 0, 0], ...held(H), right: [0, 0, 6], vrleg: [0, 0, 5], vlleg: [-5, 0, -5], rleg: [0, 0, 0], lleg: [0, 0, 0] },
        { t: 20, body: [-8, -62, 0], ...held({ pos: [-.2, .34, .56], rot: [-16, 0, 12] }), right: [-52, 10, 20], vrleg: [-20, 0, 16], vlleg: [-34, 0, 2], rleg: [-20, 0, 4], lleg: [18, 0, -4] },
      ]),
      throw: clip(13, { fade_in: 1.5, fade_out: 6 }, [
        { t: 0, body: [-4, -50, 0], left: [-96, 20, 0], right: [-40, 10, 20], rleg: [-20, 0, 4], lleg: [18, 0, -4] },
        { t: 3, body: [16, 26, 0], left: [-88, 6, 0], right: [32, 0, 24], rleg: [22, 0, 4], lleg: [-34, 0, -4], e: 'out' },
        { t: 7, body: [14, 34, 0], left: [-76, 26, 0], right: [30, 0, 24], rleg: [18, 0, 4], lleg: [-28, 0, -4] },
        { t: 13, body: [0, 0, 0], left: [-12, 0, -6], right: [0, 0, 6], rleg: [0, 0, 0], lleg: [0, 0, 0] },
      ]),
      // Lifted by the throat and driven into the ground
      slam: clip(20, { exact: true, impact: 9, fade_in: 2, fade_out: 7 }, [
        { t: 0, body: [0, 0, 0], ...held(H), right: [0, 0, 6], vrleg: [0, 0, 5], vlleg: [-5, 0, -5], rleg: [0, 0, 0], lleg: [0, 0, 0] },
        { t: 5, body: [-12, -16, 0], ...held({ pos: [-.16, .62, .34], rot: [-6, 0, 0] }), right: [34, 0, 26], vrleg: [-34, 0, 8], vlleg: [-20, 0, -8], rleg: [-16, 0, 3], lleg: [14, 0, -3] },
        (V => ({ t: 9, body: [42, 8, 0], V, left: neck, right: [40, 0, 30], vr: [-100, 0, 60], vl: [-100, 0, -60], vhead: [20, 0, 0], vrleg: [-56, 0, 14], vlleg: [-46, 0, -14], rleg: [14, 0, 3], lleg: [-66, 0, -3], e: 'in' }))(place([-.1, .2, .98], [-92, 0, 0], 42)),
        (V => ({ t: 11, body: [44, 8, 0], V, left: neck, right: [36, 0, 30], vr: [-40, 0, 75], vl: [-40, 0, -75], vhead: [-6, 0, 0], vrleg: [-14, 0, 14], vlleg: [-10, 0, -14], rleg: [16, 0, 3], lleg: [-68, 0, -3] }))(place([-.1, .2, .98], [-90, 0, 0], 44)),
        (V => ({ t: 20, body: [0, 0, 0], V, left: [-24, 0, -6], right: [0, 0, 6], vr: [-20, 0, 70], vl: [-20, 0, -70], vhead: [0, 0, 0], vrleg: [0, 0, 12], vlleg: [0, 0, -12], rleg: [0, 0, 0], lleg: [0, 0, 0] }))(place([-.1, .2, .98], [-90, 0, 0], 0)),
      ]),
      dive: clip(14, { exact: true, fade_in: 2 }, (() => {
        const V = place([-.1, -.4, 1.1], [-84, 0, 0], 78);
        return [
          { t: 0, body: [0, 0, 0], ...held(H), right: [0, 0, 6], vrleg: [0, 0, 5], vlleg: [-5, 0, -5], rleg: [0, 0, 2], lleg: [0, 0, -2] },
          { t: 3, body: [-14, 0, 0], ...held({ pos: [-.14, .5, .44], rot: [0, 0, 0] }), right: [30, 0, 26], vrleg: [10, 0, 5], vlleg: [-20, 0, -5], rleg: [-30, 0, 2], lleg: [-14, 0, -2] },
          { t: 8, body: [78, 0, 0], V, left: neck, right: [26, 0, 16], vr: [-150, 0, 30], vl: [-140, 0, -34], vhead: [15, 0, 0], vrleg: [-40, 0, 10], vlleg: [-60, 0, -10], rleg: [6, 0, 2], lleg: [18, 0, -2] },
          { t: 14, body: [80, 0, 0], V, left: neck, right: [20, 0, 14], vr: [-140, 0, 36], vl: [-150, 0, -30], vhead: [15, 0, 0], vrleg: [-60, 0, 10], vlleg: [-42, 0, -10], rleg: [12, 0, 2], lleg: [8, 0, -2] },
        ];
      })()),
      first_person_punch: clip(14, { impact: 7, fade_in: 2, fade_out: 5 }, [
        { t: 0, right: [-20, 0, 0], V: none },
        { t: 4.5, right: { rotation: [0, 0, 0] } && [-40, 24, 0], V: none },
        { t: 7, right: [-92, -20, 0], V: none, vhead: [6, 0, 0], e: 'in' },
        { t: 8.5, right: [-92, -20, 0], V: jolt(-16, 8, 6, .1), vhead: [-34, 22, 8], e: 'out' },
        { t: 14, right: [-20, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      first_person_hook: clip(14, { impact: 7, fade_in: 2, fade_out: 5 }, [
        { t: 0, right: [-20, 0, 0], V: none },
        { t: 4.5, right: [-76, 44, 0], V: none },
        { t: 7, right: [-94, -16, 0], V: none, vhead: [0, 0, 0], e: 'in' },
        { t: 9, right: [-92, -46, 0], V: jolt(-6, 26, -14, .03), vhead: [-6, 48, -14], e: 'out' },
        { t: 14, right: [-20, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      first_person_uppercut: clip(16, { impact: 9, fade_in: 2, fade_out: 6 }, [
        { t: 0, right: [-20, 0, 0], V: none },
        { t: 6, right: [-30, 10, 0], V: jolt(4, 0, 0, 0, -.06) },
        { t: 9, right: [-96, -20, 0], V: jolt(0, 0, 0, 0, .04), vhead: [10, 0, 0], e: 'in' },
        { t: 11, right: [-128, -14, 0], left: [-60, -6, 0], V: jolt(-34, 0, 0, .1, .2), vhead: [-48, 0, 0], e: 'out' },
        { t: 16, right: [-20, 0, 0], left: [-20, 0, 0], V: none, vhead: [0, 0, 0] },
      ]),
      first_person_charge: clip(20, { exact: true, fade_in: 3 }, [
        { t: 0, ...held(F), right: [-20, 0, 0] },
        { t: 20, ...held({ pos: [-.42, -.1, .56], rot: [-22, 0, 14] }), right: [-50, -4, 0], vrleg: [-20, 0, 16], vlleg: [-34, 0, 2] },
      ]),
      first_person_throw: clip(12, { fade_in: 1, fade_out: 6 }, [
        { t: 0, left: [-88, -10, 0] },
        { t: 2.5, left: [-90, 14, 0], e: 'out' },
        { t: 6, left: [-84, 24, 0] },
        { t: 12, left: [-10, 0, 0] },
      ]),
      first_person_slam: clip(20, { exact: true, impact: 9, fade_in: 2, fade_out: 7 }, [
        { t: 0, ...held(F) },
        { t: 5, ...held({ pos: [-.18, .22, .54], rot: [-4, 0, 0] }), vrleg: [-34, 0, 8], vlleg: [-20, 0, -8] },
        { t: 9, V: { pos: [-.08, -.75, 1.3], rot: [-84, 0, 0] }, left: [-52, 12, 0], vr: [-100, 0, 60], vl: [-100, 0, -60], vrleg: [-50, 0, 14], vlleg: [-42, 0, -14], e: 'in' },
        { t: 20, V: { pos: [-.08, -.75, 1.35], rot: [-86, 0, 0] }, left: [-12, 0, 0], vr: [-20, 0, 70], vl: [-20, 0, -70], vrleg: [0, 0, 12], vlleg: [0, 0, -12] },
      ]),
      first_person_dive: clip(10, { exact: true, fade_in: 2 }, [
        { t: 0, ...held(F) },
        { t: 7, ...held({ pos: [-.16, -.5, .74], rot: [-56, 0, 0] }), vrleg: [-40, 0, 10], vlleg: [-60, 0, -10] },
      ]),
    },
  });
}

// ==== Telekinesis ====
{
  // Hangs in the air with loose arms, fighting against nothing
  const float = (n, step, tilt, amp) => mirrorTime(n, (i, j) => ({
    t: j * step,
    V: { pos: [.02 * sin(i, n, .4), .05 * sin(i, n), 0], rot: [tilt + 5 * sin(i, n, .15), 8 * sin(i, n, .35), 5 * sin(i, n, .6)] },
    vr: [rnd(-22 + 12 * amp * sin(i, n, .1)), 0, rnd(46 + 14 * amp * sin(i, n, .3))], vl: [rnd(-22 + 12 * amp * sin(i, n, .55)), 0, rnd(-46 - 14 * amp * sin(i, n, .7))],
    vrleg: [rnd(12 + 16 * amp * sin(i, n, .2)), 0, 9], vlleg: [rnd(4 + 16 * amp * sin(i, n, .7)), 0, -9],
    vhead: [rnd(-12 + 8 * sin(i, n, .45)), rnd(14 * sin(i, n, .8)), 0],
  }));
  const hero = (n, right, left, extra = {}) => (k, idx) => ({ ...k, right: [rnd(right[0] + 2 * sin(idx % n, n)), right[1], right[2]], left: [rnd(left[0] + 3 * sin(idx % n, n, .3)), left[1], left[2]], ...extra });
  const none = { pos: [0, 0, 0], rot: [0, 0, 0] };
  save('telekinesis', {
    look: ['right_arm'],
    grab: clip(10, {}, [
      { t: 0, body: [0, 0, 0], right: [-20, 0, 10], left: [0, 0, -6], V: none, vr: [0, 0, 6], vl: [0, 0, -6], vrleg: [0, 0, 0], vlleg: [0, 0, 0], vhead: [0, 0, 0] },
      { t: 3, body: [6, 16, 0], right: [-60, 30, 0], left: [-20, 0, -14], V: { pos: [0, 0, 0], rot: [6, 0, 0] }, vr: [-20, 0, 60], vl: [-20, 0, -60], vrleg: [0, 0, 4], vlleg: [0, 0, -4], vhead: [-20, 0, 0] },
      { t: 6, body: [6, -8, 0], right: [-94, -10, 0], left: [-14, 0, -22], V: { pos: [0, .08, 0], rot: [-16, 0, 0] }, vr: [-34, 0, 70], vl: [-34, 0, -70], vrleg: [-10, 0, 10], vlleg: [14, 0, -10], vhead: [-30, 0, 0] },
      { t: 10, body: [0, 0, 0], right: [-90, -6, 0], left: [-8, 0, -18], V: { pos: [0, .02, 0], rot: [-8, 0, 0] }, vr: [-22, 0, 50], vl: [-22, 0, -50], vrleg: [14, 0, 9], vlleg: [-6, 0, -9], vhead: [-12, 0, 0] },
    ]),
    hold: clip(80, {}, float(8, 10, -6, 1).map(hero(8, [-90, -6, 0], [-8, 0, -18]))),
    fly: clip(80, {}, float(8, 10, 12, 1.2).map(hero(8, [-90, -6, 0], [14, 0, -12]))),
    first_person_hold: clip(80, {}, float(8, 10, -6, 1).map((k, i) => ({ ...k, right: [rnd(-82 + 2 * sin(i % 8, 8)), -10, 0] }))),
    first_person_fly: clip(80, {}, float(8, 10, 12, 1.2).map((k, i) => ({ ...k, right: [rnd(-82 + 2 * sin(i % 8, 8)), -10, 0] }))),
    moves: {
      // Both hands draw back and the victim curls up
      charge: clip(20, { fade_in: 3 }, [
        { t: 0, body: [0, 0, 0], right: [-90, -6, 0], left: [-20, 0, -14], V: none, rleg: [0, 0, 0], lleg: [0, 0, 0], vr: [-22, 0, 46], vl: [-22, 0, -46], vrleg: [10, 0, 8], vlleg: [4, 0, -8], vhead: [-10, 0, 0] },
        { t: 20, body: [-10, 22, 0], right: [-58, 26, 10], left: [-84, 6, 0], V: { pos: [0, .12, .25], rot: [34, 0, 0] }, rleg: [14, 0, 4], lleg: [-20, 0, -4], vr: [-88, -20, 0], vl: [-88, 20, 0], vrleg: [-92, 0, 6], vlleg: [-84, 0, -6], vhead: [30, 0, 0] },
      ]),
      throw: clip(14, { fade_in: 1.5, fade_out: 6 }, [
        { t: 0, body: [-6, 10, 0], right: [-60, 20, 0], left: [-70, -4, 0], rleg: [10, 0, 4], lleg: [-20, 0, -4] },
        { t: 3, body: [18, -6, 0], right: [-94, -8, 0], left: [-94, 8, 0], rleg: [26, 0, 4], lleg: [-36, 0, -4], e: 'out' },
        { t: 8, body: [16, -4, 0], right: [-90, -4, 4], left: [-90, 4, -4], rleg: [22, 0, 4], lleg: [-30, 0, -4] },
        { t: 14, body: [0, 0, 0], right: [-14, 0, 6], left: [-14, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0] },
      ]),
      // The hand closes and the victim gets squeezed
      crush: clip(18, { impact: 9, fade_in: 2, fade_out: 6 }, [
        { t: 0, right: [-90, -6, 0], left: [-8, 0, -18], body: [0, 0, 0], V: none, vr: [-22, 0, 46], vl: [-22, 0, -46], vrleg: [10, 0, 8], vlleg: [4, 0, -8], vhead: [-10, 0, 0] },
        { t: 5, right: [-104, 10, 0], left: [-20, 0, -26], body: [-6, 8, 0], V: { pos: [0, .14, 0], rot: [-10, 0, 0] }, vr: [-40, 0, 84], vl: [-40, 0, -84], vrleg: [0, 0, 20], vlleg: [0, 0, -20], vhead: [-30, 0, 0] },
        { t: 9, right: [-84, -10, 0], left: [-30, 0, -10], body: [10, -8, 0], V: { pos: [0, .08, 0], rot: [-24, 0, 0] }, vr: [6, 0, 1], vl: [6, 0, -1], vrleg: [16, 0, 0], vlleg: [16, 0, 0], vhead: [-46, 0, 0], e: 'in' },
        { t: 12, right: [-84, -10, 0], left: [-30, 0, -10], body: [10, -8, 0], V: { pos: [0, .1, 0], rot: [-22, 0, 4] }, vr: [6, 0, 2], vl: [6, 0, -2], vrleg: [20, 0, 1], vlleg: [14, 0, -1], vhead: [-42, 8, 0] },
        { t: 18, right: [-90, -6, 0], left: [-8, 0, -18], body: [0, 0, 0], V: none, vr: [-22, 0, 46], vl: [-22, 0, -46], vrleg: [10, 0, 8], vlleg: [4, 0, -8], vhead: [-10, 0, 0] },
      ]),
      first_person_charge: clip(20, { fade_in: 3 }, [
        { t: 0, right: [-82, -10, 0], V: none },
        { t: 20, right: [-66, 6, 0], left: [-76, 6, 0], V: { pos: [0, .12, .25], rot: [34, 0, 0] }, vr: [-88, -20, 0], vl: [-88, 20, 0], vrleg: [-92, 0, 6], vlleg: [-84, 0, -6], vhead: [30, 0, 0] },
      ]),
      first_person_throw: clip(13, { fade_in: 1, fade_out: 6 }, [
        { t: 0, right: [-66, 4, 0], left: [-66, -4, 0] },
        { t: 2, right: [-90, -10, 0], left: [-90, 10, 0], e: 'out' },
        { t: 7, right: [-86, -6, 0], left: [-86, 6, 0] },
        { t: 13, right: [-10, 0, 0], left: [-10, 0, 0] },
      ]),
    },
  });
}

// ==== Foot grab ====
{
  const crossed = { right: [-62, -52, 0], left: [-54, 48, 0] };
  // Lying on their back with a foot on the chest, trying to push it off
  const foot = [.1, .34, .56];
  const pinned = (n, i, amp) => {
    const V = place([.04, .13, .47], [-90, 2 * sin(i, n, .2) * amp, 0]);
    return { V, ...crossed, rleg: [-52, 0, 0], lleg: [4, 0, -1], vr: { at: [foot[0] - .1, foot[1], foot[2]] }, vl: { at: [foot[0] + .1, foot[1], foot[2]] } };
  };
  const stand = n => mirrorTime(n, (i, j) => {
    const [a, b] = kicks(.5, i % 8);
    return { t: j * 10, ...pinned(n, i, 1), vrleg: [Math.min(2, a[0] - 8), 0, 17], vlleg: [Math.min(2, b[0] - 8), 0, -17] };
  });
  // Hanging below, held by the shoulders
  const hang = (n, i, amp) => ({
    V: { pos: [0, -1.48 + .01 * sin(i, n), .35], rot: [3 * sin(i, n, .1) * amp, 180, 3 * sin(i, n, .4) * amp] },
    vr: [-164, 0, 8], vl: [-164, 0, -8],
  });
  const none = { pos: [0, 0, 0], rot: [0, 0, 0] };
  const flat = place([.04, .13, .47], [-90, 0, 0]), flatAt = lean => place([.04, .12, .47], [-90, 0, 0], lean);
  save('foot', {
    first_person: false,
    grab: clip(10, {}, [
      { t: 0, body: [0, 0, 0], right: [0, 0, 8], left: [0, 0, -8], rleg: [0, 0, 0], lleg: [0, 0, 0], V: { pos: [0, 0, .7], rot: [0, 0, 0] }, vr: [0, 0, 6], vl: [0, 0, -6], vrleg: [0, 0, 0], vlleg: [0, 0, 0] },
      { t: 4, body: [-12, 0, 0], right: [20, 0, 34], left: [20, 0, -34], rleg: [-88, 0, 0], lleg: [8, 0, -2], V: { pos: [0, 0, .8], rot: [-14, 0, 0] }, vr: [-60, 0, 50], vl: [-60, 0, -50], vrleg: [-20, 0, 4], vlleg: [-8, 0, -4], e: 'out' },
      { t: 8, body: [6, 0, 0], ...pinned(8, 0, 0), right: [-40, -30, 16], left: [-34, 28, -16], vr: [-70, 0, 60], vl: [-70, 0, -60], vrleg: [-40, 0, 14], vlleg: [-30, 0, -14], e: 'in' },
      { t: 10, body: [2, 0, 0], ...pinned(8, 0, 0), vrleg: [-10, 0, 17], vlleg: [-6, 0, -17] },
    ]),
    hold: clip(80, {}, stand(8)),
    hover: clip(80, {}, mirrorTime(8, (i, j) => {
      const [vrleg, vlleg] = kicks(1.1, i % 8);
      return { t: j * 10, ...hang(8, i, 1), ...crossed, rleg: [-10, 0, 9], lleg: [-10, 0, -9], vrleg, vlleg };
    })),
    fly: clip(24, {}, mirrorTime(4, (i, j) => ({
      t: j * 6, ...crossed, rleg: [-68, 0, 9], lleg: [-68, 0, -9],
      V: { pos: [0, -.62, 1.34], rot: [-98 + 2 * sin(i, 4), 180, 2 * sin(i, 4, .3)] },
      vr: [-168, 0, 8], vl: [-168, 0, -8], vrleg: [rnd(24 + 9 * sin(i, 4)), 0, 5], vlleg: [rnd(28 - 9 * sin(i, 4)), 0, -5],
    }))),
    moves: {
      // Presses down harder and harder, then shoves
      charge: clip(20, { fade_in: 3 }, [
        { t: 0, body: [0, 0, 0], ...crossed, V: none },
        { t: 20, body: [0, 0, 0], right: [-24, 0, 36], left: [-24, 0, -36], V: none, vrleg: [-46, 0, 17], vlleg: [-52, 0, -17] },
      ]),
      throw: clip(14, { fade_in: 1.5, fade_out: 6 }, [
        { t: 0, body: [4, 0, 0], right: [-20, 0, 30], left: [-20, 0, -30], rleg: [-20, 0, 0], lleg: [4, 0, -2] },
        { t: 3, body: [-18, 0, 0], right: [24, 0, 40], left: [24, 0, -40], rleg: [-96, 0, 0], lleg: [14, 0, -2], e: 'out' },
        { t: 7, body: [-14, 0, 0], right: [18, 0, 34], left: [18, 0, -34], rleg: [-84, 0, 0], lleg: [12, 0, -2] },
        { t: 14, body: [0, 0, 0], right: [0, 0, 6], left: [0, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0] },
      ]),
      // A full swing, like kicking a ball
      kick: clip(18, { exact: true, impact: 9, fade_in: 2, fade_out: 6 }, [
        { t: 0, body: [0, 0, 0], ...crossed, rleg: [-52, 0, 0], lleg: [4, 0, -3], V: flat },
        { t: 5, body: [14, 20, 0], right: [30, 0, 40], left: [-50, 0, -40], rleg: [62, 0, 4], lleg: [-6, 0, -3], V: flatAt(14) },
        { t: 9, body: [-8, -10, 0], right: [-30, 0, 44], left: [20, 0, -44], rleg: [-52, 0, 0], lleg: [6, 0, -3], V: flatAt(-8), e: 'in' },
        { t: 11, body: [-20, -16, 0], right: [-60, 0, 44], left: [36, 0, -44], rleg: [-108, 0, 0], lleg: [16, 0, -3], V: place([.04, .5, .95], [-80, 0, 0], -20), e: 'out' },
        { t: 18, body: [0, 0, 0], right: [0, 0, 6], left: [0, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: flat },
      ]),
      // Knee up, then all the way down
      slam: clip(20, { exact: true, impact: 9, fade_in: 2, fade_out: 7 }, [
        { t: 0, body: [0, 0, 0], ...crossed, rleg: [-52, 0, 0], lleg: [4, 0, -3], V: flat, vr: [-60, 0, 30], vl: [-60, 0, -30], vrleg: [-8, 0, 17], vlleg: [-8, 0, -17] },
        { t: 6, body: [-10, 0, 0], right: [-120, 0, 30], left: [-120, 0, -30], rleg: [-98, 0, 0], lleg: [6, 0, -3], V: flat, vr: [-110, 0, 30], vl: [-110, 0, -30], vrleg: [-14, 0, 17], vlleg: [-14, 0, -17], vhead: [16, 0, 0] },
        { t: 9, body: [14, 0, 0], right: [30, 0, 34], left: [30, 0, -34], rleg: [-58, 0, 0], lleg: [-10, 0, -3], V: flatAt(14), vr: [-95, 0, 50], vl: [-95, 0, -50], vrleg: [-62, 0, 17], vlleg: [-56, 0, -17], vhead: [40, 0, 0], e: 'in' },
        { t: 11, body: [14, 0, 0], right: [26, 0, 34], left: [26, 0, -34], rleg: [-58, 0, 0], lleg: [-10, 0, -3], V: flatAt(14), vr: [-40, 0, 72], vl: [-40, 0, -72], vrleg: [-10, 0, 17], vlleg: [-6, 0, -17], vhead: [-6, 0, 0] },
        { t: 20, body: [0, 0, 0], right: [0, 0, 6], left: [0, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0], V: flat, vr: [-20, 0, 70], vl: [-20, 0, -70], vrleg: [0, 0, 14], vlleg: [0, 0, -14], vhead: [0, 0, 0] },
      ]),
      // Rides them down feet first
      dive: clip(14, { exact: true, fade_in: 2 }, [
        { t: 0, body: [0, 0, 0], right: [-60, 0, 30], left: [-60, 0, -30], rleg: [-10, 0, 6], lleg: [-10, 0, -6], ...hang(8, 0, 0), vrleg: [0, 0, 5], vlleg: [0, 0, -5] },
        { t: 6, body: [-6, 0, 0], right: [-150, 0, 34], left: [-150, 0, -34], rleg: [-16, 0, 6], lleg: [6, 0, -6], V: { pos: [0, -1.08, .1], rot: [-90, 180, 0] }, vr: [-100, 0, 40], vl: [-110, 0, -36], vrleg: [-60, 0, 10], vlleg: [-46, 0, -10], vhead: [10, 0, 0] },
        { t: 14, body: [-6, 0, 0], right: [-156, 0, 30], left: [-156, 0, -30], rleg: [-14, 0, 6], lleg: [4, 0, -6], V: { pos: [0, -1.08, .1], rot: [-90, 180, 0] }, vr: [-110, 0, 36], vl: [-100, 0, -40], vrleg: [-46, 0, 10], vlleg: [-60, 0, -10], vhead: [10, 0, 0] },
      ]),
    },
  });
}

// ==== Shove without holding anyone ====
save('shove', {
  moves: {
    charge: clip(20, { fade_in: 3 }, [
      { t: 0, body: [0, 0, 0], right: [-40, -6, 4], left: [-40, 6, -4], rleg: [0, 0, 0], lleg: [0, 0, 0] },
      { t: 20, body: [-10, 30, 0], right: [18, -10, 18], left: [-70, 24, 0], rleg: [16, 0, 4], lleg: [-20, 0, -4] },
    ]),
    throw: clip(13, { fade_in: 1.5, fade_out: 6 }, [
      { t: 0, body: [-4, 14, 0], right: [-40, -4, 8], left: [-60, 10, 0], rleg: [12, 0, 4], lleg: [-20, 0, -4] },
      { t: 3, body: [20, -6, 0], right: [-94, -8, 0], left: [-94, 8, 0], rleg: [28, 0, 4], lleg: [-38, 0, -4], e: 'out' },
      { t: 7, body: [17, -4, 0], right: [-88, -4, 0], left: [-88, 4, 0], rleg: [22, 0, 4], lleg: [-30, 0, -4] },
      { t: 13, body: [0, 0, 0], right: [-10, 0, 6], left: [-10, 0, -6], rleg: [0, 0, 0], lleg: [0, 0, 0] },
    ]),
    first_person_charge: clip(20, { fade_in: 3 }, [
      { t: 0, right: [-60, -4, 0], left: [-60, 4, 0] },
      { t: 20, right: [-74, 10, 0], left: [-84, 14, 0] },
    ]),
    first_person_throw: clip(13, { fade_in: 1, fade_out: 6 }, [
      { t: 0, right: [-62, 0, 0], left: [-62, 0, 0] },
      { t: 2, right: [-90, -10, 0], left: [-90, 10, 0], e: 'out' },
      { t: 6, right: [-86, -6, 0], left: [-86, 6, 0] },
      { t: 13, right: [-10, 0, 0], left: [-10, 0, 0] },
    ]),
  },
});
// ==== Flying through the air after being thrown: on their back, arms and legs flailing ====
save('thrown', {
  hold: clip(24, {}, Array.from({ length: 13 }, (_, i) => {
    const a = sin(i, 4), b = sin(i, 6, .25); // Arms and legs at different speeds
    return {
      t: i * 2, V: { pos: [0, 0, 0], rot: [-78, 0, 0] }, vhead: [25, 0, 0],
      vr: [rnd(-70 + 28 * a), 0, rnd(38 + 10 * b)], vl: [rnd(-70 + 28 * b), 0, rnd(-38 - 10 * a)],
      vrleg: [rnd(-34 + 20 * b), 0, 7], vlleg: [rnd(-34 - 20 * b), 0, -7],
    };
  })),
});
console.log('ok', fs.readdirSync(OUT).join(' '));
