// Alles wat Lara levend maakt, los van hoe ze getekend is: lippen, hoofd, ogen en adem.
const ruis = (t, s) => (Math.sin(t * 1.1 + s * 7.3) + Math.sin(t * 1.73 + s * 3.1) * .7 + Math.sin(t * .61 + s * 5.7) * .9) / 2.6;
export const zacht = x => { x = Math.min(1, Math.max(0, x)); return x * x * (3 - 2 * x); };
// Per klank: open, breedte, rond, tong, onderlip onder de tanden, dichtgeknepen
const STAND = {aa: [1, .99, 0, .3, 0, 0], E: [.62, 1.12, 0, .3, 0, 0], e: [.36, 1, 0, .2, 0, 0], I: [.34, 1.22, 0, .15, 0, 0], O: [.74, .74, .8, .1, 0, 0], U: [.27, .56, 1, 0, 0, 0],
  PP: [0, .97, 0, 0, 0, 1], FF: [.13, 1.02, 0, 0, 1, 0], DD: [.17, 1.03, 0, .8, 0, 0], TH: [.18, 1.03, 0, 1, 0, 0], nn: [.18, 1.03, 0, .85, 0, 0], kk: [.27, 1, 0, .1, 0, 0], CH: [.2, .74, .6, 0, 0, 0], SS: [.1, 1.12, 0, 0, 0, 0], RR: [.25, .95, .15, .4, 0, 0]};
// Hoe vlug elk deel van de mond volgt: kaak, breedte, tuiten, tong, bijten, dichtknijpen. De kaak is zwaar, dichtknijpen gaat vlug.
const VEER = [950, 520, 480, 1100, 1500, 1900], DEMP = [50, 40, 38, 60, 66, 74];
const RUST = [0, 1.06, 0, 0, 0, 0];
export class Leven {
  constructor() { this.t = Math.random() * 40; this.m = RUST.slice(); this.v = [0, 0, 0, 0, 0, 0]; this.kijk = [0, 0]; this.oog = [0, 0]; this.oogdoel = [0, 0]; this.sprong = 0; this.knip = -9; this.volgendeKnip = this.t + 1.5; this.br = 0; this.oor = [0, 0]; this.oorv = [0, 0]; this.trek = 3; this.traag = 0; this.vt = 0; this.scheef = 0; this.kr = 1; this.lach = 1; this.h = [0, 0, 0]; }
  stap(dt, {k, praat, nadruk, rustig, straks, kracht = 1}) {
    const t = this.t += dt, r = rustig ? .2 : 1, p = praat;
    // mond: gewogen klanken, met rust als aanvulling, over een veer zodat de lippen gewicht krijgen
    let som = 0; const d = [0, 0, 0, 0, 0, 0]; for (const c in k) { const s = STAND[c]; if (!s) continue; som += k[c]; for (let i = 0; i < 6; i++) d[i] += k[c] * s[i]; }
    const rust = Math.max(0, 1 - som), deel = Math.max(1, som); for (let i = 0; i < 6; i++) d[i] = (d[i] + rust * RUST[i]) / deel;
    // De lippen nemen de vorm van de volgende klinker al wat aan terwijl de medeklinker nog klinkt.
    const s = straks && STAND[straks.v]; if (s) for (const i of [1, 2]) d[i] += (s[i] - d[i]) * .55 * straks.deel; this.kr += (kracht - this.kr) * (1 - Math.exp(-dt * 14)); d[0] *= this.kr;
    for (let q = 0; q < 4; q++) for (let i = 0; i < 6; i++) { const h = dt / 4; this.v[i] += ((d[i] - this.m[i]) * VEER[i] - this.v[i] * DEMP[i]) * h; this.m[i] += this.v[i] * h; }
    this.open = Math.max(0, this.m[0]) * (1 - .92 * zacht(this.m[5] * 1.25));
    // onderkant van de lip en de kin lopen een tikje achter en veren na
    for (let q = 0; q < 2; q++) { const h = dt / 2; this.vt += ((this.open - this.traag) * 620 - this.vt * 34) * h; this.traag += this.vt * h; } this.scheef = .5 * ruis(t * .9, 9) * r; this.lach += ((p > .5 ? .45 : 1) - this.lach) * (1 - Math.exp(-dt * 4));
    const f = 1 - Math.exp(-dt * 5), H = [(.55 + .55 * p) * ruis(t * .55, 4) + .35 * p * ruis(t * 1.4, 2) + this.kijk[0] * .6, .45 * ruis(t * .5, 6) + p * .55 * ruis(t * 1.7, 7) + nadruk * .7 * p + this.kijk[1] * .5, (.5 + .8 * p) * ruis(t * .65, 8)];
    for (let i = 0; i < 3; i++) this.h[i] += (H[i] * r - this.h[i]) * f; this.adem = Math.sin(t * 1.4) * r;
    this.zwaai = r * (1.1 * ruis(t * .8, 1) + 1.2 * ruis(t * 1.1 - .4, 4) * p) - this.h[0] * 1.3 - this.h[2] * 1.2;
    if (t > this.volgendeKnip) { this.knip = t; this.volgendeKnip = t + (Math.random() < .15 ? .35 : 1.8 + Math.random() * 3.4); }
    const kn = t - this.knip; this.dicht = zacht(kn < .07 ? kn / .07 : kn < .11 ? 1 : 1 - (kn - .11) / .15);
    if (t > this.sprong) { this.sprong = t + .7 + Math.random() * (p > .5 ? 1.6 : 2.6); const weg = Math.random() < (p > .5 ? .3 : .22); this.oogdoel = weg ? [(Math.random() - .5) * 2, (Math.random() - .6) * 1.3] : [(Math.random() - .5) * .3, (Math.random() - .5) * .2]; if (weg && Math.random() < .4) this.volgendeKnip = Math.min(this.volgendeKnip, t); }
    for (let i = 0; i < 2; i++) this.oog[i] += (this.oogdoel[i] * r + this.kijk[i] * .8 - this.oog[i]) * (1 - Math.exp(-dt * 34));
    this.br += ((r * (.25 * ruis(t * .5, 3) + p * Math.max(0, ruis(t * 1.1, 2))) + nadruk * .55 * p) - this.br) * (1 - Math.exp(-dt * 12));
    // Oren, voor wie er kan mee bewegen: rustig meeveren en af en toe een vlugge trek.
    if (t > this.trek) { this.trek = t + 2 + Math.random() * 5; this.oorv[Math.random() < .5 ? 0 : 1] += (3 + Math.random() * 2) * r; }
    for (let i = 0; i < 2; i++) { const doel = (.05 * ruis(t * .7, 11 + i) + .05 * p * Math.max(0, ruis(t * 1.6, 13 + i))) * r; this.oorv[i] += ((doel - this.oor[i]) * 260 - this.oorv[i] * 17) * Math.min(dt, .034); this.oor[i] += this.oorv[i] * Math.min(dt, .034); }
    return this;
  }
}
