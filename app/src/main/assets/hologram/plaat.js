// Laat een getekend of fotorealistisch portret leven: hoofd, kaak, wenkbrauwen, blik, ademhaling,
// oogleden met meebewegende wimpers en natuurlijke Nederlandse lipbewegingen op spraak.
import { Leven, zacht } from "./leven.js";

const KOP = `precision highp float;
attribute vec2 p, q;
varying vec2 u;
uniform vec2 uMaat, uSchaal, uPlek, uGez, uStraal, uKop, uMond, uOogL, uOogR, uBlik, uOor;
uniform vec3 uHoofd, uMondVorm;
uniform vec4 uVak, uOorL, uOorR;
uniform float uEigen, uNek, uKin, uKaak, uBrauw, uBrY, uAdem, uZwaai, uOogMaat, uFoto;

float bol(vec2 p, vec2 c, vec2 r){
  vec2 d = (p - c) / r;
  return exp(-dot(d, d));
}

vec2 oor(vec2 p, vec4 o, float h){
  vec2 d = (p - o.xy) / o.zw;
  float w = o.z > 0.0 ? (1.0 - smoothstep(0.55, 1.15, length(d))) * h : 0.0;
  vec2 v = vec2(o.x, o.y + o.w);
  vec2 k = p - v;
  float c = cos(w), s = sin(w);
  return vec2(c * k.x - s * k.y, s * k.x + c * k.y) - k;
}

vec2 beweeg(vec2 p){
  vec2 q = p;
  q += oor(p, uOorL, uOor.x) + oor(p, uOorR, uOor.y);

  // Kaak en kin veren zacht verticaal mee (bij fotorealistisch zonder nek/kaaklijn te versmallen)
  float bx = (p.x - uMond.x) / (uGez.x * mix(1.05, 0.86, uFoto));
  float kaakW = smoothstep(uMond.y - mix(4.0, 3.0, uFoto), uKin - mix(14.0, 8.0, uFoto), p.y)
              * (1.0 - smoothstep(uKin + mix(4.0, 2.0, uFoto), uKin + mix(90.0, 26.0, uFoto), p.y))
              * exp(-bx * bx * bx * bx);
  q.y += uKaak * kaakW;

  // Subtiele mondhoek-meebeweging bij fotorealistische portretten (strikt boven de kin)
  if (uFoto > 0.5) {
    float bovenKin = 1.0 - smoothstep(uKin - 20.0, uKin - 4.0, p.y);
    vec2 hoekL = vec2(uMond.x - uGez.x * 0.44, uMond.y - 2.0);
    vec2 hoekR = vec2(uMond.x + uGez.x * 0.44, uMond.y - 2.0);
    vec2 hoekStraal = vec2(uGez.x * 0.24, uGez.y * 0.14);
    float wL = bol(p, hoekL, hoekStraal) * bovenKin;
    float wR = bol(p, hoekR, hoekStraal) * bovenKin;
    q.x += (wR - wL) * (uMondVorm.x * 2.2 - uMondVorm.y * 1.1);
    q.y -= (wL + wR) * (uMondVorm.z * 1.1);
  }

  // Wenkbrauwen
  vec2 brStraal = vec2(uGez.x * mix(0.42, 0.40, uFoto), uGez.x * mix(0.16, 0.14, uFoto));
  q.y -= uBrauw * (bol(p, vec2(uOogL.x, uBrY), brStraal) + bol(p, vec2(uOogR.x, uBrY), brStraal));

  // Oogblik
  q += uBlik * (bol(p, uOogL, vec2(uOogMaat)) + bol(p, uOogR, vec2(uOogMaat)));

  // 3D-hoofddraai en knikken rond het nekpunt
  vec2 d = (p - uKop) / uStraal;
  float w = (1.0 - smoothstep(mix(0.70, 0.84, uFoto), mix(1.18, 1.34, uFoto), length(d)))
          * (1.0 - smoothstep(uKin - mix(10.0, 6.0, uFoto), uKin + uGez.y * mix(0.75, 0.85, uFoto), p.y));
  vec2 e = (p - uKop) / (uGez * mix(1.12, 1.18, uFoto));
  float z = mix(0.62, 0.56, uFoto) * uGez.x * sqrt(max(0.0, 1.0 - dot(e, e)));
  q.x += w * z * sin(uHoofd.x);
  q.y += w * z * sin(uHoofd.y);
  vec2 k = q - vec2(uKop.x, uNek);
  float c = cos(uHoofd.z), s = sin(uHoofd.z);
  q = mix(q, vec2(uKop.x, uNek) + vec2(c * k.x - s * k.y, s * k.x + c * k.y), w);
  q += vec2(uHoofd.x * mix(26.0, 20.0, uFoto), uHoofd.y * mix(18.0, 14.0, uFoto)) * w;

  // Zachte haarbeweging naast de schouders
  q.x += uZwaai * smoothstep(uKop.y, uKin + mix(60.0, 50.0, uFoto), p.y)
                * (1.0 - smoothstep(uKin + mix(90.0, 95.0, uFoto), uKin + mix(300.0, 310.0, uFoto), p.y))
                * smoothstep(uGez.x * mix(0.80, 0.85, uFoto), uGez.x * mix(1.50, 1.55, uFoto), abs(p.x - uKop.x));

  // Rustige ademhaling van borst en schouders
  float ademMask = smoothstep(uKin + mix(20.0, 14.0, uFoto), uKin + mix(140.0, 120.0, uFoto), p.y)
                 * (1.0 - smoothstep(uMaat.y - mix(90.0, 110.0, uFoto), uMaat.y, p.y));
  q.y -= uAdem * ademMask;
  if (uFoto > 0.5) q.x += (p.x - uKop.x) * (uAdem * 0.0022) * ademMask;
  return q;
}

void main(){
  vec2 a = uVak.xy + p * uVak.zw;
  vec2 b = beweeg(a) * uSchaal + uPlek;
  u = mix(p, q, uEigen);
  gl_Position = vec4(b.x * 2.0 - 1.0, 1.0 - b.y * 2.0, 0.0, 1.0);
}`;

const VERF = `precision mediump float;
varying vec2 u;
uniform sampler2D t;
void main(){
  gl_FragColor = texture2D(t, u);
}`;

// Klassieke getekende stijlen (768 x hoogte).
export const PLATEN = {
  tekenfilm: {
    hoogte: 1280, kader: [392, 860, 1200, 1230], gez: [165, 190], kop: [394, 385], straal: [330, 370],
    mond: [394, 490, 2.02, 1.42], kin: 572, kaak: 9, brY: 283, brauw: 9, oogL: [306, 372], oogR: [480, 372], oogMaat: 34, blik: [7, 3.5], zwaai: 5,
    lid: [
      { a: [248, 368], b: [347, 388], x: 296, boven: 285, onder: 446, huid: "#e48f6b", plooi: "#c66d4c", rand: "#1a0e0b", dik: 7 },
      { a: [439, 390], b: [534, 368], x: 488, boven: 285, onder: 446, huid: "#e48f6b", plooi: "#c66d4c", rand: "#1a0e0b", dik: 7 },
    ],
    lijn: [334, 481, 340, 486, 350, 492, 360, 495, 372, 497.5, 394, 499, 412, 497, 425, 494, 438, 489, 444, 484, 449, 480],
    op: 7, neer: 33, lip: [14, 34, 19, 74],
    binnen: { boven: "#3f110d", onder: "#742219", tand: "#fcefdc", tong: "#cf6150", inkt: 0 },
  },
  kat: {
    vlak: [-96, 60, 960, 1120], kader: [384, 1000, 1070, 1010], gez: [300, 270], kop: [388, 420], straal: [390, 370],
    mond: [389, 512, 2.4, 1.4], kin: 625, kaak: 9, brY: 312, brauw: 7, oogL: [300, 387], oogR: [480, 387], oogMaat: 36, blik: [7, 4], zwaai: 3,
    oren: [205, 215, 100, 115, 570, 215, 100, 115],
    lidplek: [200, 310],
    lid: [
      { a: [226, 386], b: [337, 386], x: 281, boven: 336, onder: 434, rond: [281, 386, 55, 49], rand: "#4a200c", dik: 5 },
      { a: [444, 386], b: [551, 386], x: 497, boven: 336, onder: 434, rond: [497, 386, 54, 49], rand: "#4a200c", dik: 5 },
    ],
    lijn: [326.5, 504.0, 340, 509.8, 350, 513.0, 362, 515.0, 375, 511.5, 383, 506.2, 388.5, 502.0, 394, 506.2, 402, 511.5, 415, 515.0, 427, 513.0, 437, 509.8, 450.5, 504.0],
    op: 4, neer: 44, rek: 0.3, tuit: 0.5, rondte: 1.15, lip: [8, 36, 34, 105], hoektand: [0.25, 5, 15],
    binnen: { boven: "#2b0b0d", onder: "#7d2a2d", tand: "#fff8ec", tong: "#ef8d88", inkt: 0 },
  },
};

// Fotorealistische 640 x 857 portretmodellen.
export const FOTO_MODELLEN = {
  zara: {
    vlak: [0, 0, 640, 857], kader: [320, 640, 857, 857], gez: [62, 86], kop: [318, 178], straal: [155, 215],
    mond: [318, 231, 0.88, 0.74], kin: 268, kaak: 4.6, brY: 149, brauw: 3.4, oogL: [288, 170], oogR: [348, 170], oogMaat: 8.5, blik: [1.8, 0.9], zwaai: 2.5,
    lid: [
      { a: [272, 169.5], b: [304, 171.5], x: 288, boven: 157.5, huidY: [153.5, 158.0], wimperOpen: 164.5, onder: 174.5, buiten: -1, wimperLengte: 4.3, huidTop: "#9a6c54", huid: "#855b47", huidRand: "#6e4737", plooi: "#4f2f22", rand: "#1d0f0b", dik: 1.7 },
      { a: [332, 171.5], b: [365, 169.0], x: 348, boven: 157.5, huidY: [153.5, 158.0], wimperOpen: 164.5, onder: 174.5, buiten: 1, wimperLengte: 4.3, huidTop: "#9e7058", huid: "#8d5e4a", huidRand: "#724938", plooi: "#4f2f22", rand: "#1d0f0b", dik: 1.7 },
    ],
    lijn: [294, 229.4, 299, 230.8, 305, 231.9, 311, 232.6, 318, 233.0, 325, 232.6, 331, 231.9, 337, 230.8, 342, 229.4],
    op: 4.6, neer: 9.4, rek: 0.42, tuit: 0.58, rondte: 1.05, zak: 2.1, tanden: 0.68, lip: [6.8, 12.5, 9.5, 24],
    binnen: { boven: "#190608", onder: "#47171a", tand: "#dfd6cc", tong: "#944643", inkt: 0 },
  },
  lara: {
    vlak: [0, 0, 640, 857], kader: [320, 640, 857, 857], gez: [64, 88], kop: [322, 168], straal: [130, 165],
    mond: [322, 225, 0.90, 0.74], kin: 266, kaak: 4.5, brY: 139, brauw: 3.2, oogL: [290, 158], oogR: [353, 158], oogMaat: 8.5, blik: [1.8, 0.9], zwaai: 2.6,
    lid: [
      { a: [274, 158], b: [306, 160], x: 290, boven: 147.5, huidY: [145.5, 150.0], wimperOpen: 154.0, onder: 163.5, buiten: -1, wimperLengte: 3.5, huidTop: "#c8a08a", huid: "#b08672", huidRand: "#916957", plooi: "#6e4c3d", rand: "#241612", dik: 1.5 },
      { a: [337, 160], b: [368, 158], x: 353, boven: 147.5, huidY: [145.5, 150.0], wimperOpen: 154.0, onder: 163.5, buiten: 1, wimperLengte: 3.5, huidTop: "#c8a08a", huid: "#b08672", huidRand: "#916957", plooi: "#6e4c3d", rand: "#241612", dik: 1.5 },
    ],
    lijn: [295, 222.8, 301, 224.2, 307, 225.2, 314, 225.8, 322, 226.2, 330, 225.8, 337, 225.2, 343, 224.2, 349, 222.8],
    op: 4.6, neer: 9.5, rek: 0.42, tuit: 0.58, rondte: 1.05, zak: 2.0, tanden: 0.66, lip: [6.8, 13, 9.5, 24.5],
    binnen: { boven: "#190608", onder: "#47171a", tand: "#e2d9d0", tong: "#964946", inkt: 0 },
  },
  elena: {
    vlak: [0, 0, 640, 857], kader: [320, 640, 857, 857], gez: [58, 80], kop: [322, 156], straal: [125, 158],
    mond: [322, 204, 0.85, 0.70], kin: 242, kaak: 4.1, brY: 128, brauw: 3.0, oogL: [292, 145], oogR: [352, 145], oogMaat: 8.0, blik: [1.6, 0.8], zwaai: 2.5,
    lid: [
      { a: [277, 145], b: [307, 147], x: 292, boven: 136.5, huidY: [135.0, 139.5], wimperOpen: 143.0, onder: 150.5, buiten: -1, wimperLengte: 3.3, huidTop: "#d4b09c", huid: "#be9884", huidRand: "#9e7967", plooi: "#7c5a4a", rand: "#2a1c17", dik: 1.4 },
      { a: [337, 147], b: [366, 145], x: 352, boven: 136.5, huidY: [135.0, 139.5], wimperOpen: 143.0, onder: 150.5, buiten: 1, wimperLengte: 3.3, huidTop: "#d4b09c", huid: "#be9884", huidRand: "#9e7967", plooi: "#7c5a4a", rand: "#2a1c17", dik: 1.4 },
    ],
    lijn: [297, 201.0, 302, 202.4, 308, 203.4, 315, 204.0, 322, 204.4, 329, 204.0, 336, 203.4, 342, 202.4, 347, 201.0],
    op: 4.2, neer: 8.8, rek: 0.42, tuit: 0.58, rondte: 1.05, zak: 1.9, tanden: 0.64, lip: [6.4, 12, 9.0, 22.5],
    binnen: { boven: "#190608", onder: "#47171a", tand: "#e4dbd2", tong: "#994c49", inkt: 0 },
  },
  nina: {
    vlak: [0, 0, 640, 857], kader: [320, 640, 857, 857], gez: [62, 86], kop: [320, 168], straal: [130, 165],
    mond: [320, 220, 0.90, 0.74], kin: 264, kaak: 4.5, brY: 140, brauw: 3.2, oogL: [290, 158], oogR: [350, 156], oogMaat: 8.5, blik: [1.8, 0.9], zwaai: 2.6,
    lid: [
      { a: [275, 158], b: [306, 160], x: 290, boven: 148.0, huidY: [146.5, 151.0], wimperOpen: 155.0, onder: 163.0, buiten: -1, wimperLengte: 3.5, huidTop: "#c89f86", huid: "#b1856c", huidRand: "#906550", plooi: "#6d4836", rand: "#241510", dik: 1.5 },
      { a: [335, 158], b: [365, 156], x: 350, boven: 147.0, huidY: [145.5, 150.0], wimperOpen: 154.0, onder: 162.0, buiten: 1, wimperLengte: 3.5, huidTop: "#c89f86", huid: "#b1856c", huidRand: "#906550", plooi: "#6d4836", rand: "#241510", dik: 1.5 },
    ],
    lijn: [293, 218.0, 299, 219.5, 305, 220.4, 312, 221.0, 320, 221.4, 328, 221.0, 335, 220.4, 341, 219.5, 347, 218.0],
    op: 4.5, neer: 9.3, rek: 0.40, tuit: 0.56, rondte: 1.05, zak: 2.0, tanden: 0.70, lip: [6.8, 12.5, 9.5, 24],
    binnen: { boven: "#190608", onder: "#47171a", tand: "#e3dad1", tong: "#964946", inkt: 0 },
  },
  zora: {
    vlak: [0, 0, 640, 857], kader: [320, 640, 857, 857], gez: [72, 98], kop: [324, 206], straal: [148, 185],
    mond: [324, 275, 0.98, 0.80], kin: 315, kaak: 5.2, brY: 171, brauw: 3.8, oogL: [282, 194], oogR: [364, 194], oogMaat: 10.0, blik: [2.0, 1.0], zwaai: 2.6,
    lid: [
      { a: [262, 194], b: [303, 197], x: 282, boven: 181.0, huidY: [177.5, 184.0], wimperOpen: 191.0, onder: 203.0, buiten: -1, wimperLengte: 4.8, huidTop: "#b37e58", huid: "#976442", huidRand: "#754a2f", plooi: "#54321e", rand: "#190d09", dik: 2.0 },
      { a: [344, 197], b: [384, 194], x: 364, boven: 181.0, huidY: [177.5, 184.0], wimperOpen: 191.0, onder: 203.0, buiten: 1, wimperLengte: 4.8, huidTop: "#b37e58", huid: "#976442", huidRand: "#754a2f", plooi: "#54321e", rand: "#190d09", dik: 2.0 },
    ],
    lijn: [294, 273.0, 300, 274.5, 307, 275.5, 315, 276.2, 324, 276.8, 333, 276.2, 341, 275.5, 348, 274.5, 355, 273.0],
    op: 5.2, neer: 10.8, rek: 0.42, tuit: 0.58, rondte: 1.05, zak: 2.4, tanden: 0.68, lip: [7.6, 14.5, 10.8, 27.5],
    binnen: { boven: "#190608", onder: "#47171a", tand: "#dfd6cc", tong: "#944643", inkt: 0 },
  },
};

// Per-portret (dx, dy) uitlijning t.o.v. het basisprofiel van elk model.
export const BEELD_VERSCHUIVING = {
  zarahoogstaart: [0, 0], zaravierbasis: [-1, -9], zarahalfop: [-1, 3], zarazijstaart: [-1, -9],
  zarablazer: [0, -9], zaracoltrui: [0, -9], zaraspijker: [1, -9], zaratshirt: [0, -10], zaraonesie: [0, -9],
  zaracoltruihalfop: [0, -8], zaracoltruihoogstaart: [0, 2], zaracoltruizijstaart: [0, -9],
  zaraonesiehalfop: [1, -4], zaraonesiehoogstaart: [0, -8], zaraonesiezijstaart: [0, -9],
  flarablazer: [0, 0], flarablouse: [0, 0], flaracoltrui: [1, 21], jeans: [-2, -6],
  laratshirt: [0, 0], laraonesie: [0, 0], plarabun: [1, 7], klzwart: [0, 0], klkoper: [0, 0],
  felenablazer: [0, 0], pelenacoltrui: [3, 38], pelenaspijker: [1, 21], elenatshirt: [1, 2],
  elenaonesie: [0, 0], elenastaart: [0, 0], pelenabun: [0, 3], pelenakoper: [0, 0],
  fninablazer: [0, 0], pninacoltrui: [-1, 32], pninaspijker: [0, 9], ninatshirt: [0, -1],
  ninaonesie: [0, 0], ninastaart: [-1, 0], pninabun: [1, 35], pninazwart: [0, 0],
  zaraslank: [0, 0], pzarablazer: [0, 0], pzaracoltrui: [0, 0], pzaraspijker: [0, 0],
  pzaratshirt: [0, -1], pzaraonesie: [0, 0], zorahalfop: [0, 3], zorahoogstaart: [0, 4], zorazijstaart: [0, 0],
};

function verschuifProfiel(basis, dx, dy) {
  if (!dx && !dy) return basis;
  const lijn = [];
  for (let i = 0; i < basis.lijn.length; i += 2) lijn.push(basis.lijn[i] + dx, basis.lijn[i + 1] + dy);
  return {
    ...basis,
    kop: [basis.kop[0] + dx, basis.kop[1] + dy],
    mond: [basis.mond[0] + dx, basis.mond[1] + dy, basis.mond[2], basis.mond[3]],
    kin: basis.kin + dy,
    brY: basis.brY + dy,
    oogL: [basis.oogL[0] + dx, basis.oogL[1] + dy],
    oogR: [basis.oogR[0] + dx, basis.oogR[1] + dy],
    lid: basis.lid.map(l => ({
      ...l,
      a: [l.a[0] + dx, l.a[1] + dy],
      b: [l.b[0] + dx, l.b[1] + dy],
      x: l.x + dx,
      boven: l.boven + dy,
      huidY: l.huidY ? [l.huidY[0] + dy, l.huidY[1] + dy] : [l.boven - 4 + dy, l.boven + 1 + dy],
      wimperOpen: (l.wimperOpen ?? (l.boven + 7)) + dy,
      onder: l.onder + dy,
    })),
    lijn,
  };
}

export function isFotoModel(naam) {
  return naam in FOTO_MODELLEN;
}

export class Plaat {
  constructor(doek, naam, beeld, lid, beeldSleutel = "") {
    this.doek = doek;
    this.isFoto = isFotoModel(naam);
    const basis = this.isFoto ? FOTO_MODELLEN[naam] : (PLATEN[naam] || PLATEN.tekenfilm);
    const [dx, dy] = this.isFoto ? (BEELD_VERSCHUIVING[beeldSleutel] || [0, 0]) : [0, 0];
    this.c = this.isFoto ? verschuifProfiel(basis, dx, dy) : basis;
    this.H = this.c.hoogte || (this.isFoto ? 857 : 960);
    this.leven = new Leven();
    this.klaar = false;
    this.zoom = 1;
    this.hoofd = [0, 0, 0];
    this.leun = 0;
    this.wenk = 0;
    this.vorm = { spreid: 0, rond: 0, bijt: 0, knijp: 0, tong: 0, lift: 0 };
    this.mondVormShader = [0, 0, 0];
    this.oogHuid = [];
    this.oogDoek = this.isFoto ? document.createElement("canvas") : null;
    this.oogG = this.oogDoek ? this.oogDoek.getContext("2d") : null;

    const gl = this.gl = doek.getContext("webgl", { alpha: true, antialias: true, premultipliedAlpha: true, powerPreference: "low-power" });
    if (!gl) throw new Error("dit toestel heeft geen WebGL");
    const P = this.P = gl.createProgram();
    for (const [s, b] of [[gl.VERTEX_SHADER, KOP], [gl.FRAGMENT_SHADER, VERF]]) {
      const x = gl.createShader(s);
      gl.shaderSource(x, b);
      gl.compileShader(x);
      if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x));
      gl.attachShader(P, x);
    }
    gl.linkProgram(P);
    gl.useProgram(P);
    this.u = new Proxy({}, { get: (o, k) => (k in o ? o[k] : (o[k] = gl.getUniformLocation(P, k))) });

    const X = 72, Y = 90, v = [], d = [];
    for (let y = 0; y <= Y; y++) for (let x = 0; x <= X; x++) v.push(x / X, y / Y);
    for (let y = 0; y < Y; y++) for (let x = 0; x < X; x++) {
      const a = y * (X + 1) + x, b = a + X + 1;
      d.push(a, b, a + 1, a + 1, b, b + 1);
    }
    this.n = d.length;
    this.vast = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, this.vast);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(v), gl.STATIC_DRAW);
    this.dVast = gl.createBuffer();
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dVast);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(d), gl.STATIC_DRAW);
    const a = gl.getAttribLocation(P, "p");
    gl.enableVertexAttribArray(a);
    gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
    this.aP = a;
    this.aQ = gl.getAttribLocation(P, "q");
    this.maakMond();

    const c = this.c;
    if (this.isFoto) {
      const x0 = Math.min(c.lid[0].a[0], c.mond[0] - 46) - 18;
      const x1 = Math.max(c.lid[1].b[0], c.mond[0] + 46) + 18;
      const y0 = c.lid[0].boven - 10;
      const y1 = c.kin + 14;
      this.vak = [x0, y0, x1 - x0, y1 - y0];
      this.f = 3.0;
    } else {
      const x0 = Math.min(c.lid[0].a[0], c.mond[0] - 32 * c.mond[2]) - 14;
      const x1 = Math.max(c.lid[1].b[0], c.mond[0] + 32 * c.mond[2]) + 14;
      const y0 = c.lid[0].boven - 4;
      const y1 = c.kin + 20;
      this.vak = [x0, y0, x1 - x0, y1 - y0];
      this.f = c.gez[0] < 120 ? 2.4 : 1.6;
    }
    this.laag = document.createElement("canvas");
    this.laag.width = Math.ceil(this.vak[2] * this.f);
    this.laag.height = Math.ceil(this.vak[3] * this.f);
    this.g = this.laag.getContext("2d");
    this.tP = this.textuur();
    this.tL = this.textuur();

    if (lid) {
      const i = new Image();
      i.onload = () => { this.lid = i; };
      i.src = lid;
    }
    this.laden = new Promise((ok, fout) => {
      const i = new Image();
      i.onload = () => {
        gl.bindTexture(gl.TEXTURE_2D, this.tP);
        gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE);
        gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, i);
        gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
        if (this.isFoto) this.bouwOogHuid(i);
        this.klaar = true;
        ok();
      };
      i.onerror = () => fout(new Error("de tekening laadde niet"));
      i.src = beeld;
    });
  }

  textuur() {
    const gl = this.gl, t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    return t;
  }

  bouwOogHuid(img) {
    this.oogHuid = this.c.lid.map(l => {
      const buiten = l.buiten || 1;
      const sx0 = Math.max(0, Math.floor(l.a[0] - (buiten < 0 ? 10 : 5)));
      const sx1 = Math.min(img.naturalWidth || 640, Math.ceil(l.b[0] + (buiten > 0 ? 10 : 5)));
      const sw = Math.max(12, sx1 - sx0);
      const [hy0, hy1] = l.huidY || [l.boven - 4, l.boven + 1];
      const sh = Math.max(2, hy1 - hy0);
      const lap = document.createElement("canvas");
      lap.width = sw * 2;
      lap.height = 32;
      const lg = lap.getContext("2d");
      lg.imageSmoothingEnabled = true;
      lg.imageSmoothingQuality = "high";
      lg.drawImage(img, sx0, hy0, sw, sh, 0, 0, lap.width, lap.height);
      lg.globalAlpha = 0.16;
      lg.fillStyle = l.huid;
      lg.fillRect(0, 0, lap.width, lap.height);
      lg.globalAlpha = 1;
      return { lap, sx0, sw };
    });
  }

  maakMond() {
    const c = this.c, l = c.lijn, N = this.N = 56, K = this.K = 16;
    const a = l[0], b = l[l.length - 2], cx = (a + b) / 2, hw = (b - a) / 2;
    const randMarge = this.isFoto ? 1.82 : 1.75;
    const x0 = cx - hw * randMarge, x1 = cx + hw * randMarge;
    this.mm = { cx, hw };
    this.kolom = [];
    const lijn = x => {
      if (x <= a) return l[1];
      if (x >= b) return l[l.length - 1];
      let i = 0;
      while (l[i + 2] < x) i += 2;
      return l[i + 1] + (l[i + 3] - l[i + 1]) * (x - l[i]) / (l[i + 2] - l[i]);
    };
    const glad = this.isFoto ? 1.5 : 2;
    for (let i = 0; i <= N; i++) {
      const t = i / N;
      const x = t < 0.15 ? x0 + (a - x0) * t / 0.15
        : t > 0.85 ? b + (x1 - b) * (t - 0.85) / 0.15
        : a + (b - a) * (t - 0.15) / 0.70;
      this.kolom.push([x, (lijn(x - glad) + 2 * lijn(x) + lijn(x + glad)) / 4]);
    }
    const d = [];
    for (const o of [0, (N + 1) * (K + 1)]) {
      for (let y = 0; y < K; y++) for (let x = 0; x < N; x++) {
        const p = o + y * (N + 1) + x, q = p + N + 1;
        d.push(p, q, p + 1, p + 1, q, q + 1);
      }
    }
    const gl = this.gl;
    this.nM = d.length;
    this.dM = gl.createBuffer();
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dM);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(d), gl.STATIC_DRAW);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dVast);
    this.pM = new Float32Array((N + 1) * (K + 1) * 8);
    this.bM = gl.createBuffer();
    this.rand = [];
  }

  zetSpraak(s, dt) {
    if (!this.isFoto) return;
    const k = (s && s.k) || {}, straks = s && s.straks;
    let spreidDoel = (k.I || 0) * 1.0 + (k.E || 0) * 0.48 + (k.SS || 0) * 0.72 + (k.e || 0) * 0.14;
    let rondDoel = (k.U || 0) * 1.08 + (k.O || 0) * 0.84 + (k.CH || 0) * 0.56 + (k.RR || 0) * 0.18;
    const bijtDoel = (k.FF || 0) * 1.05;
    const knijpDoel = (k.PP || 0) * 1.0;
    const tongDoel = (k.TH || 0) * 1.0 + (k.nn || 0) * 0.85 + (k.DD || 0) * 0.80 + (k.RR || 0) * 0.45;
    if (straks && straks.deel > 0) {
      if (straks.v === "U") rondDoel = Math.max(rondDoel, 0.72 * straks.deel);
      else if (straks.v === "O") rondDoel = Math.max(rondDoel, 0.56 * straks.deel);
      else if (straks.v === "I") spreidDoel = Math.max(spreidDoel, 0.65 * straks.deel);
      else if (straks.v === "E") spreidDoel = Math.max(spreidDoel, 0.34 * straks.deel);
    }
    spreidDoel = Math.min(1.1, spreidDoel);
    rondDoel = Math.min(1.1, rondDoel);
    const liftDoel = spreidDoel * 0.85 - rondDoel * 0.35 - (k.aa || 0) * 0.30;
    const snel = 1 - Math.exp(-Math.min(dt, 0.05) * 16);
    const heelSnel = 1 - Math.exp(-Math.min(dt, 0.05) * 22);
    const v = this.vorm;
    v.spreid += (spreidDoel - v.spreid) * snel;
    v.rond += (rondDoel - v.rond) * snel;
    v.bijt += (bijtDoel - v.bijt) * heelSnel;
    v.knijp += (knijpDoel - v.knijp) * heelSnel;
    v.tong += (tongDoel - v.tong) * snel;
    v.lift += (liftDoel - v.lift) * snel;
  }

  beweegMond(L) {
    if (this.isFoto) { this.beweegMondFoto(L); return; }
    const c = this.c, V = c.vlak || [0, 0, 768, this.H], { cx, hw } = this.mm;
    const [, br, rond, , bijt, knijp] = L.m, o = L.open, na = Math.max(0, L.traag);
    const dikte = 0.24 * rond - 0.16 * Math.min(1, o) - 0.3 * knijp, hoek = -(L.lach - 0.7) * 1.6;
    const [lb, hb, lo, ho] = c.lip, w = Math.max(0.5, 1 + (br - 1.06) * (br > 1.06 ? c.rek ?? 0.85 : c.tuit ?? 0.85));
    const v = this.pM, N = this.N, K = this.K;
    let i = 0;
    this.rand = [];
    this.gat = o * (c.op + c.neer);
    const val = (y, lip, eind) => 1 - zacht((y - lip) / (eind - lip));
    for (const onder of [0, 1]) for (let r = 0; r <= K; r++) for (let k = 0; k <= N; k++) {
      const [x, s] = this.kolom[k], q = (x - cx) / hw;
      const open = Math.abs(q) < 1 ? Math.pow(1 - Math.pow(Math.abs(q), (c.rondte ? 2 : 2.3) + rond), c.rondte || 0.85) : 0;
      const af = r / K * (onder ? ho : hb), y = onder ? s + af : s - af;
      const g = 1 - zacht((Math.abs(q) - 1) / 0.34), d = val(af, onder ? lo : lb, onder ? ho : hb);
      const dx = onder ? val(af, lo * 0.8, lo + (ho - lo) * 0.6) : d;
      const lip = onder ? lo : lb, vol = Math.min(af, lip) * dikte * d * (1 - 0.5 * Math.min(1, q * q));
      const los = onder ? o + (na - o) * zacht(af / (lip * 1.1)) : o, kant = 1 + L.scheef * 0.16 * q;
      const dy = onder
        ? d * kant * (open * los * c.neer * (1 - 0.35 * bijt) - open * knijp * 1.6 - open * bijt * 3) + vol
        : -d * (open * o * c.op * (1 + rond * 0.5) - open * knijp * 1.2) - vol;
      const nx = cx + (x - cx) * (1 + (w - 1) * g * dx);
      const ny = y + dy + ((c.zak || 0) * o * Math.min(1, q * q) + (hoek + L.scheef * q) * Math.min(1, q * q)) * g * d;
      v[i++] = nx; v[i++] = ny; v[i++] = (x - V[0]) / V[2]; v[i++] = (y - V[1]) / V[3];
      if (!r && Math.abs(q) <= 1.001) {
        const n = k;
        if (onder) { const punt = this.rand.find(z => z[3] === n); if (punt) punt[2] = ny; }
        else this.rand.push([nx, ny, ny, n]);
      }
    }
  }

  beweegMondFoto(L) {
    const c = this.c, V = c.vlak, { cx, hw } = this.mm;
    const [, br, rondL, , bijtL, knijpL] = L.m, fv = this.vorm;
    const rond = Math.min(1.0, 0.45 * rondL + 0.55 * fv.rond);
    const spreid = Math.min(1.0, 0.45 * Math.max(0, (br - 1.05) / 0.17) + 0.55 * fv.spreid);
    const bijt = Math.min(1.0, Math.max(bijtL, fv.bijt * 0.85));
    const knijp = Math.min(1.0, Math.max(knijpL, fv.knijp * 0.85));
    const oRuw = L.open;
    const o = oRuw * (1 - 0.16 * spreid * (1 - 0.4 * oRuw)) * (1 - 0.15 * bijt);
    const na = Math.max(0, L.traag);
    const dikte = 0.14 * rond - 0.07 * Math.min(1, o) - 0.05 * spreid - 0.18 * knijp;
    const hoek = -(L.lach - 0.68) * 0.85 - fv.lift * 1.05 + rond * 0.35;
    const [lb, hb, lo, ho] = c.lip;
    const w = Math.max(0.82, Math.min(1.08, 1.0 + spreid * 0.07 - rond * 0.16 - knijp * 0.03));
    this.mondVormShader = [Math.max(-0.18, Math.min(0.12, w - 1)), rond * 0.55, fv.lift * 0.65];

    const v = this.pM, N = this.N, K = this.K;
    let i = 0;
    this.rand = [];
    this.gat = o * (c.op + c.neer);
    const val = (y, lip, eind) => 1 - zacht((y - lip) / (eind - lip));
    const qSpan = Math.max(0.84, 1.0 - 0.14 * rond);
    const boogMacht = 2.0 + 0.35 * spreid - 0.25 * rond;
    const rondKrom = 1.20 + 0.25 * rond;
    const zakBasis = c.zak ?? 2.1;

    for (const onder of [0, 1]) for (let r = 0; r <= K; r++) for (let k = 0; k <= N; k++) {
      const [x, s] = this.kolom[k], q = (x - cx) / hw, aq = Math.abs(q), qEff = aq / qSpan;
      const open = qEff < 1 ? Math.pow(1 - Math.pow(qEff, boogMacht), rondKrom) : 0;
      const middenBoog = Math.exp(-q * q * 2.6);
      const af = r / K * (onder ? ho : hb), y = onder ? s + af : s - af;
      const g = 1 - zacht((aq - 1.05) / 0.65);
      const gHoek = 1 - zacht((aq - 1.12) / 0.60);
      const lipBinnen = 1 - zacht((aq - 0.85) / 0.25);
      const d = val(af, onder ? lo : lb, onder ? ho : hb);
      const dx = onder ? val(af, lo * 0.8, lo + (ho - lo) * 0.6) : d;
      const lip = onder ? lo : lb;
      const vol = Math.min(af, lip) * dikte * d * (0.55 + 0.45 * middenBoog) * lipBinnen;
      const los = onder ? o + (na - o) * zacht(af / (lip * 1.1)) : o;
      const kant = 1 + L.scheef * 0.10 * q;
      const fOnderLift = bijt * (1.6 + 1.2 * middenBoog) * lipBinnen;
      const fBovenLift = bijt * 1.4 * middenBoog * lipBinnen;
      const pDruk = knijp * 0.90 * lipBinnen;
      const bovenLift = (0.64 + 0.34 * spreid + 0.06 * rond) * (0.62 + 0.50 * middenBoog);
      const hoekZak = (zakBasis + 1.1 * rond - 1.6 * spreid) * o * zacht((aq - 0.20) / 0.75);

      const dy = onder
        ? d * kant * (open * los * c.neer * (1 - 0.38 * bijt) - fOnderLift - pDruk) + vol
        : -d * (open * o * c.op * bovenLift + fBovenLift - pDruk * 0.65) - vol;
      const nx = cx + (x - cx) * (1 + (w - 1) * g * dx);
      const hoekCurve = Math.min(1, q * q);
      const ny = y + dy + (hoekZak + (hoek + L.scheef * 0.8 * q) * hoekCurve) * gHoek * d;
      v[i++] = nx; v[i++] = ny; v[i++] = (x - V[0]) / V[2]; v[i++] = (y - V[1]) / V[3];
      if (!r && aq <= 1.001) {
        const n = k;
        if (onder) { const punt = this.rand.find(z => z[3] === n); if (punt) punt[2] = ny; }
        else this.rand.push([nx, ny, ny, n]);
      }
    }
  }

  set kijk(v) { this.leven.kijk = v; }

  tekenOogledenFoto(g, c, dicht) {
    const f = this.f;
    for (let idx = 0; idx < c.lid.length; idx++) {
      const l = c.lid[idx], bron = this.oogHuid[idx], buiten = l.buiten || (idx === 0 ? -1 : 1);
      const yOpen = l.wimperOpen ?? (l.boven + 7);
      const yBoog = yOpen + (l.onder - yOpen) * dicht;
      const yTop = l.boven - 3.0;
      const xL = l.a[0] - (buiten < 0 ? 8.5 : 3.0);
      const xR = l.b[0] + (buiten > 0 ? 8.5 : 3.0);
      const yHoekL = l.a[1] + (buiten < 0 ? -1.4 + 2.4 * dicht : 0.4 * dicht);
      const yHoekR = l.b[1] + (buiten > 0 ? -1.4 + 2.4 * dicht : 0.4 * dicht);
      const yCtrl = 2 * yBoog - 0.5 * (yHoekL + yHoekR);
      const yMax = Math.max(yBoog, yHoekL, yHoekR) + 3.0;

      const pad = 4, bx0 = xL - pad, by0 = yTop - pad, bw = (xR - xL) + pad * 2;
      const bh = Math.max(14, (yMax - yTop) + pad * 2 + 4);
      const od = this.oogDoek, og = this.oogG;
      const ow = Math.ceil(bw * f), oh = Math.ceil(bh * f);
      if (od.width !== ow || od.height !== oh) { od.width = ow; od.height = oh; }
      og.setTransform(1, 0, 0, 1, 0, 0);
      og.clearRect(0, 0, ow, oh);
      og.setTransform(f, 0, 0, f, -bx0 * f, -by0 * f);
      og.lineCap = og.lineJoin = "round";

      og.save();
      og.beginPath();
      og.moveTo(xL, yHoekL + 0.6);
      og.bezierCurveTo(xL + (l.x - xL) * 0.10, yTop + 0.6, l.x - (l.x - xL) * 0.44, yTop - 0.8, l.x, yTop - 0.8);
      og.bezierCurveTo(l.x + (xR - l.x) * 0.44, yTop - 0.8, xR - (xR - l.x) * 0.10, yTop + 0.6, xR, yHoekR + 0.6);
      og.quadraticCurveTo(l.x, yCtrl + 1.4, xL, yHoekL + 0.6);
      og.closePath();
      og.clip();

      if (bron) {
        og.drawImage(bron.lap, 0, 0, bron.lap.width, bron.lap.height, bron.sx0, yTop - 1.5, bron.sw, (yMax - yTop) + 3.0);
      } else {
        const fb = og.createLinearGradient(0, yTop, 0, yBoog + 1);
        fb.addColorStop(0, l.huidTop || l.huid);
        fb.addColorStop(0.65, l.huid);
        fb.addColorStop(1, l.huidRand || l.huid);
        og.fillStyle = fb;
        og.fillRect(bx0, by0, bw, bh);
      }

      const bolY = yTop + (yBoog - yTop) * 0.60;
      const bolGrad = og.createRadialGradient(l.x, bolY, 1.5, l.x, bolY, (xR - xL) * 0.46);
      bolGrad.addColorStop(0, `rgba(255, 228, 206, ${0.15 * dicht})`);
      bolGrad.addColorStop(0.65, `rgba(255, 228, 206, ${0.04 * dicht})`);
      bolGrad.addColorStop(1, "rgba(45, 20, 12, 0.10)");
      og.fillStyle = bolGrad;
      og.fillRect(bx0, by0, bw, bh);

      const plooiY = l.boven + 2.4 + (yBoog - yOpen) * 0.22;
      const pax = l.a[0] + (l.x - l.a[0]) * 0.14, pbx = l.b[0] - (l.b[0] - l.x) * 0.14;
      og.beginPath();
      og.moveTo(pax, yHoekL - (yHoekL - plooiY) * 0.36);
      og.quadraticCurveTo(l.x, plooiY, pbx, yHoekR - (yHoekR - plooiY) * 0.36);
      og.strokeStyle = l.plooi;
      og.globalAlpha = 0.28 * (0.45 + 0.55 * dicht);
      og.lineWidth = 1.45;
      og.stroke();
      og.globalAlpha = 1;

      const randSchaduw = og.createLinearGradient(0, yBoog - 3.6, 0, yBoog + 1.4);
      randSchaduw.addColorStop(0, "rgba(28, 12, 8, 0)");
      randSchaduw.addColorStop(0.75, `rgba(28, 12, 8, ${0.24 * dicht})`);
      randSchaduw.addColorStop(1, `rgba(22, 9, 6, ${0.42 * dicht})`);
      og.fillStyle = randSchaduw;
      og.fillRect(bx0, yBoog - 3.8, bw, 6.0);
      og.restore();

      og.save();
      og.globalCompositeOperation = "destination-in";
      const vVeer = og.createLinearGradient(0, yTop - 1.2, 0, yMax);
      const tTop = Math.min(0.40, 4.0 / Math.max(8, yMax - yTop + 1.2));
      vVeer.addColorStop(0, "rgba(0,0,0,0)");
      vVeer.addColorStop(tTop, "rgba(0,0,0,1)");
      vVeer.addColorStop(0.92, "rgba(0,0,0,1)");
      vVeer.addColorStop(1, "rgba(0,0,0,0)");
      og.fillStyle = vVeer;
      og.fillRect(bx0, by0, bw, bh);

      const hVeer = og.createLinearGradient(xL - 0.5, 0, xR + 0.5, 0);
      hVeer.addColorStop(0, "rgba(0,0,0,0)");
      hVeer.addColorStop(0.14, "rgba(0,0,0,1)");
      hVeer.addColorStop(0.86, "rgba(0,0,0,1)");
      hVeer.addColorStop(1, "rgba(0,0,0,0)");
      og.fillStyle = hVeer;
      og.fillRect(bx0, by0, bw, bh);
      og.restore();

      const dek = zacht(dicht / 0.16);
      g.save();
      g.globalAlpha = dek;
      g.drawImage(od, 0, 0, ow, oh, bx0, by0, bw, bh);

      const ax = l.a[0] - (buiten < 0 ? 3.2 : 0.4), bx = l.b[0] + (buiten > 0 ? 3.2 : 0.4);
      if (dicht < 0.94) {
        g.globalAlpha = dek * (1 - dicht * 0.65) * 0.34;
        g.beginPath();
        g.moveTo(ax, yHoekL + 0.6);
        g.quadraticCurveTo(l.x, yCtrl + 2.8, bx, yHoekR + 0.6);
        g.strokeStyle = "rgba(18, 7, 5, 1)";
        g.lineWidth = 2.2;
        g.stroke();
      }

      const puntOpBoog = t => {
        const it = 1 - t;
        return [it * it * ax + 2 * it * t * l.x + t * t * bx, it * it * yHoekL + 2 * it * t * yCtrl + t * t * yHoekR];
      };
      const segs = 12;
      g.strokeStyle = l.rand;
      for (let s = 0; s < segs; s++) {
        const t0 = s / segs, t1 = (s + 1) / segs, tm = (t0 + t1) * 0.5;
        const uOut = buiten < 0 ? (1 - tm) : tm;
        const p0 = puntOpBoog(t0), p1 = puntOpBoog(t1);
        g.globalAlpha = dek * (0.48 + 0.46 * Math.sin(tm * Math.PI)) * (0.72 + 0.28 * uOut);
        g.lineWidth = l.dik * (0.42 + 0.72 * uOut) * (0.82 + 0.22 * dicht);
        g.beginPath();
        g.moveTo(p0[0], p0[1]);
        g.lineTo(p1[0], p1[1]);
        g.stroke();
      }

      const aantal = 15, basisLen = l.wimperLengte || 3.8, draaiY = -0.62 + 1.48 * zacht(dicht);
      for (let i = 0; i < aantal; i++) {
        const t = 0.07 + (i / (aantal - 1)) * 0.88, uOut = buiten < 0 ? (1 - t) : t;
        const [rx, ry] = puntOpBoog(t);
        const varLen = 0.82 + 0.28 * Math.sin(i * 2.7 + idx);
        const len = basisLen * (0.34 + 0.82 * Math.pow(uOut, 0.85)) * varLen * (0.85 + 0.2 * dicht);
        const dirX = buiten * (0.28 + 0.72 * uOut) + (t - 0.5) * 0.25, dirY = draaiY + (1 - uOut) * 0.14;
        const norm = Math.hypot(dirX, dirY) || 1;
        const ex = rx + (dirX / norm) * len, ey = ry + (dirY / norm) * len;
        const cx = (rx + ex) * 0.5 + buiten * 0.35, cy = (ry + ey) * 0.5 + (dicht > 0.45 ? 0.45 : -0.35);
        g.globalAlpha = dek * (0.36 + 0.42 * uOut) * (0.75 + 0.25 * dicht);
        g.strokeStyle = l.rand;
        g.lineWidth = 0.44 + 0.38 * uOut;
        g.beginPath();
        g.moveTo(rx, ry);
        g.quadraticCurveTo(cx, cy, ex, ey);
        g.stroke();
      }
      g.restore();
    }
  }

  teken2d(L) {
    if (this.isFoto) { this.teken2dFoto(L); return; }
    const g = this.g, c = this.c;
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, this.laag.width, this.laag.height);
    g.setTransform(this.f, 0, 0, this.f, -this.vak[0] * this.f, -this.vak[1] * this.f);
    g.lineCap = g.lineJoin = "round";

    if (L.dicht > 0.02) for (const l of c.lid) {
      if (l.rond && this.lid) {
        const [x, y, rx, ry] = l.rond, top = y - ry, bodem = y + ry * 0.55, h = top + (bodem - top) * L.dicht;
        const bol = ry * (L.dicht - 0.45) * 0.9, dik = l.dik * (0.6 + 0.5 * L.dicht);
        const rand = () => { g.moveTo(x - rx - 5, h - bol * 0.6); g.quadraticCurveTo(x, h + bol * 1.4, x + rx + 5, h - bol * 0.6); };
        g.save(); g.beginPath(); g.ellipse(x, y, rx + 7, ry + 7, 0, 0, 7); g.clip(); g.save(); g.beginPath();
        if (L.dicht < 0.9) { rand(); g.lineTo(x + rx + 9, top - 9); g.lineTo(x - rx - 9, top - 9); g.closePath(); g.clip(); }
        g.drawImage(this.lid, c.lidplek[0], c.lidplek[1]); g.restore(); g.beginPath(); rand(); g.strokeStyle = l.rand; g.lineWidth = dik; g.stroke(); g.restore(); continue;
      }
      const y = l.boven + (l.onder - l.boven) * L.dicht, m = l.dik * 0.55;
      g.beginPath(); g.moveTo(l.a[0] - m, l.a[1] - m); g.quadraticCurveTo(l.x, l.boven - 2 - l.dik * 1.6, l.b[0] + m, l.b[1] - m); g.quadraticCurveTo(l.x, y, l.a[0] - m, l.a[1] - m); g.fillStyle = l.huid; g.fill();
      g.beginPath(); g.moveTo(...l.a); g.quadraticCurveTo(l.x, y, ...l.b); g.strokeStyle = l.rand; g.lineWidth = l.dik; g.stroke();
      if (L.dicht > 0.4) {
        const q = 0.22, h = l.boven + (l.onder - l.boven) * 0.30, ax = l.a[0] + (l.x - l.a[0]) * q, bx = l.b[0] - (l.b[0] - l.x) * q;
        g.globalAlpha = (L.dicht - 0.4) / 0.6; g.beginPath(); g.moveTo(ax, l.a[1] - (l.a[1] - h) * 0.42); g.quadraticCurveTo(l.x, h, bx, l.b[1] - (l.b[1] - h) * 0.42); g.strokeStyle = l.plooi; g.lineWidth = l.dik * 0.4; g.stroke(); g.globalAlpha = 1;
      }
    }

    if (this.gat < 0.6) return;
    const B = c.binnen, R = this.rand, n = R.length - 1, w = R[n][0] - R[0][0], M = R[n >> 1], hoog = Math.max(0, M[2] - M[1]);
    const vlak = (a, b) => { g.beginPath(); R.forEach((r, i) => g[i ? "lineTo" : "moveTo"](r[0], r[1] + a)); for (let i = n; i >= 0; i--) g.lineTo(R[i][0], R[i][2] + b); g.closePath(); };
    g.save(); vlak(-1.5, 1.5); g.clip();
    const v = g.createLinearGradient(0, M[1], 0, M[2]); v.addColorStop(0, B.boven); v.addColorStop(1, B.onder); g.fillStyle = v; g.fillRect(R[0][0], c.mond[1] - 60, w, 160);
    const tong = Math.max(0.25, L.m[3]) * Math.max(0, hoog) * 0.55; g.fillStyle = B.tong; g.beginPath(); g.ellipse(M[0], M[2] + hoog * 0.10, w * 0.27, tong, 0, 0, 7); g.fill();
    if (B.inkt > 1) { g.strokeStyle = B.boven; g.lineWidth = B.inkt; g.stroke(); }
    if (c.hoektand) {
      const z = zacht((hoog / c.neer - 0.12) / 0.3); g.fillStyle = B.tand;
      for (const q of [-1, 1]) {
        const i = Math.round(n / 2 + q * n * c.hoektand[0]), b = c.hoektand[1], l = c.hoektand[2] * z, x = R[i][0], y = R[i][1] - 3;
        g.beginPath(); g.moveTo(x - b, y); g.quadraticCurveTo(x - b * 0.5, y + l * 0.7, x, y + l + 3); g.quadraticCurveTo(x + b * 0.5, y + l * 0.7, x + b, y); g.closePath(); g.fill();
      }
      return g.restore();
    }
    const th = (c.tanden ?? 1) * Math.min(hoog * 0.46, c.neer * 0.30) * (1 - 0.6 * L.m[2]) * zacht((hoog / c.neer - 0.10) / 0.22);
    const boog = (i, y) => { const q = 2 * i / n - 1; return (R[0][1] + R[n][1]) / 2 + (R[n][1] - R[0][1]) / 2 * q + (y - (R[0][1] + R[n][1]) / 2) * (1 - q * q); };
    if (th > 0.8) {
      g.beginPath();
      for (let i = 0; i <= n; i++) g[i ? "lineTo" : "moveTo"](R[i][0], R[i][1] - 3);
      for (let i = n; i >= 0; i--) {
        const q = 2 * i / n - 1, h = th * 1.5 * Math.max(0, 1 - Math.pow(Math.abs(q) / 0.86, 4));
        g.lineTo(R[i][0], h ? Math.min(boog(i, M[1] + th), R[i][1] + h) : R[i][1] - 3);
      }
      g.closePath(); g.fillStyle = B.tand; g.fill();
      if (B.inkt > 1) { g.strokeStyle = B.boven; g.lineWidth = B.inkt; g.stroke(); }
    }
    g.restore();
  }

  teken2dFoto(L) {
    const g = this.g, c = this.c;
    g.setTransform(1, 0, 0, 1, 0, 0);
    g.clearRect(0, 0, this.laag.width, this.laag.height);
    g.setTransform(this.f, 0, 0, this.f, -this.vak[0] * this.f, -this.vak[1] * this.f);
    g.lineCap = g.lineJoin = "round";

    if (L.dicht > 0.015) this.tekenOogledenFoto(g, c, L.dicht);
    if (this.gat < 0.45 || !this.rand.length) return;
    const B = c.binnen, R = this.rand, n = R.length - 1, w = R[n][0] - R[0][0], M = R[n >> 1];
    const hoog = Math.max(0, M[2] - M[1]);
    if (hoog < 0.4) return;

    const vlak = (a, b) => {
      g.beginPath();
      R.forEach((r, idx) => g[idx ? "lineTo" : "moveTo"](r[0], r[1] + a));
      for (let i = n; i >= 0; i--) g.lineTo(R[i][0], R[i][2] + b);
      g.closePath();
    };
    const trekLipRand = index => {
      g.beginPath();
      R.forEach((r, idx) => g[idx ? "lineTo" : "moveTo"](r[0], r[index]));
    };

    g.save();
    vlak(-1.2, 1.2);
    g.clip();

    const v = g.createLinearGradient(0, M[1] - 1, 0, M[2] + 2);
    v.addColorStop(0, B.boven);
    v.addColorStop(0.55, B.onder);
    v.addColorStop(1, "#22080a");
    g.fillStyle = v;
    g.fillRect(R[0][0] - 2, M[1] - 24, w + 4, 72);

    const tongLift = Math.max(L.m[3], this.vorm.tong);
    const tongH = Math.max(0.22, tongLift) * hoog * 0.50;
    const tongY = M[2] + hoog * (0.12 - 0.24 * Math.min(1, tongLift));
    const tongGrad = g.createRadialGradient(M[0], tongY, 1, M[0], tongY + hoog * 0.06, w * 0.30);
    tongGrad.addColorStop(0, B.tong);
    tongGrad.addColorStop(0.7, "rgba(110, 42, 42, 0.40)");
    tongGrad.addColorStop(1, "rgba(40, 12, 14, 0)");
    g.fillStyle = tongGrad;
    g.beginPath();
    g.ellipse(M[0], tongY, w * (0.26 - 0.05 * Math.min(1, this.vorm.rond)), Math.max(1.0, tongH), 0, 0, Math.PI * 2);
    g.fill();

    const rondEff = Math.max(L.m[2], this.vorm.rond * 0.95);
    const spreidEff = Math.max(Math.max(0, (L.m[1] - 1.06) / 0.16), this.vorm.spreid);
    const bijtEff = Math.max(L.m[4], this.vorm.bijt);
    const openNorm = hoog / c.neer;

    const rustLipY = this.kolom[this.N >> 1][1];
    const snijRandY = rustLipY + 0.95;
    const bovenZichtH = Math.max(0, snijRandY - M[1]);
    const rondDek = 1 - 0.72 * zacht((rondEff - 0.22) / 0.55);
    const tandSchaal = 0.88 + 0.18 * (c.tanden ?? 0.68);
    const onderKlankZicht = zacht((openNorm - 0.34) / 0.32) * (1 - 0.85 * bijtEff) * (1 - 0.72 * rondEff);
    const onderZichtH = Math.min(hoog * 0.34, c.neer * 0.34) * tandSchaal * onderKlankZicht;

    if (onderZichtH > 0.45) {
      const obW = w * 0.72, obX0 = M[0] - obW * 0.5, obTop = M[2] - onderZichtH, obBot = M[2] + 2.0, nOnder = 6, oTw = obW / nOnder;
      const onderPunten = [];
      for (let i = 0; i < nOnder; i++) {
        const xL = obX0 + i * oTw, xM = xL + oTw * 0.5, xR = xL + oTw;
        const boogO = nx => Math.pow(Math.abs(nx), 2.0) * (onderZichtH * 0.28);
        const yM = obTop + boogO((xM - M[0]) / (obW * 0.5));
        const yL = obTop + boogO((xL - M[0]) / (obW * 0.5)) + 0.26;
        const yR = obTop + boogO((xR - M[0]) / (obW * 0.5)) + 0.26;
        onderPunten.push({ xL, xM, xR, yL, yM, yR });
      }
      g.save();
      g.beginPath();
      g.moveTo(obX0 - 1, obBot + 1);
      g.lineTo(onderPunten[0].xL, onderPunten[0].yL + 0.3);
      for (let i = 0; i < nOnder; i++) { const p = onderPunten[i]; g.quadraticCurveTo(p.xM, p.yM - 0.10, p.xR, p.yR); }
      g.lineTo(obX0 + obW + 1, obBot + 1);
      g.closePath();
      g.clip();

      const gO = g.createLinearGradient(0, obTop, 0, obBot);
      gO.addColorStop(0, "#dfd6cc"); gO.addColorStop(0.55, "#c5bab0"); gO.addColorStop(1, "#846b64");
      g.fillStyle = gO;
      g.fillRect(obX0 - 2, obTop - 1, obW + 4, (obBot - obTop) + 3);
      for (let i = 1; i < nOnder; i++) {
        const p = onderPunten[i], lijnG = g.createLinearGradient(0, p.yL - 0.2, 0, obBot);
        lijnG.addColorStop(0, "rgba(44, 16, 17, 0.30)"); lijnG.addColorStop(0.65, "rgba(44, 16, 17, 0.15)"); lijnG.addColorStop(1, "rgba(44, 16, 17, 0.04)");
        g.strokeStyle = lijnG; g.lineWidth = 0.40; g.beginPath(); g.moveTo(p.xL, p.yL - 0.1); g.lineTo(p.xL, obBot); g.stroke();
      }
      const hO = g.createLinearGradient(obX0, 0, obX0 + obW, 0);
      hO.addColorStop(0, "rgba(22, 6, 8, 0.82)"); hO.addColorStop(0.20, "rgba(22, 6, 8, 0.28)");
      hO.addColorStop(0.38, "rgba(22, 6, 8, 0.06)"); hO.addColorStop(0.62, "rgba(22, 6, 8, 0.06)");
      hO.addColorStop(0.80, "rgba(22, 6, 8, 0.28)"); hO.addColorStop(1, "rgba(22, 6, 8, 0.82)");
      g.fillStyle = hO;
      g.fillRect(obX0 - 2, obTop - 1, obW + 4, (obBot - obTop) + 3);
      trekLipRand(2); g.strokeStyle = "rgba(24, 7, 9, 0.42)"; g.lineWidth = 2.6; g.stroke();
      g.restore();

      g.save();
      g.beginPath();
      g.moveTo(onderPunten[0].xL, onderPunten[0].yL + 0.3);
      for (let i = 0; i < nOnder; i++) { const p = onderPunten[i]; g.quadraticCurveTo(p.xM, p.yM - 0.10, p.xR, p.yR); }
      g.strokeStyle = "rgba(38, 14, 15, 0.28)"; g.lineWidth = 0.45; g.stroke();
      g.restore();
    }

    const bovenDek = rondDek * zacht((bovenZichtH - 0.35) / 0.75) * (0.85 + 0.15 * Math.max(spreidEff, bijtEff));
    if (bovenZichtH > 0.40 && bovenDek > 0.04) {
      const delen = [
        { b: 0.72, d: 0.82 }, { b: 0.86, d: 0.93 }, { b: 0.88, d: 0.92 }, { b: 1.12, d: 1.00 },
        { b: 1.12, d: 1.00 }, { b: 0.88, d: 0.92 }, { b: 0.86, d: 0.93 }, { b: 0.72, d: 0.82 },
      ];
      const somB = delen.reduce((acc, p) => acc + p.b, 0), boogW = w * 0.84, startX = M[0] - boogW * 0.5, topY = M[1] - 4.0;
      const naden = [], punten = [], boogKrom = Math.min(2.0, Math.max(1.0, bovenZichtH * 0.34));
      let cx = startX;
      for (let i = 0; i < delen.length; i++) {
        const tw = (delen[i].b / somB) * boogW, xL = cx, xM = cx + tw * 0.5, xR = cx + tw;
        const boog = nx => Math.pow(Math.abs(nx), 1.9) * boogKrom;
        const tandExtra = (1 - delen[i].d) * Math.min(1.6, bovenZichtH * 0.45);
        const yM = snijRandY - tandExtra - boog((xM - M[0]) / (boogW * 0.5));
        const yL = snijRandY - tandExtra - boog((xL - M[0]) / (boogW * 0.5)) - 0.34;
        const yR = snijRandY - tandExtra - boog((xR - M[0]) / (boogW * 0.5)) - 0.34;
        punten.push({ xL, xM, xR, yL, yM, yR });
        if (i > 0) naden.push({ x: xL, yBot: Math.min(yL, punten[i - 1].yR) });
        cx = xR;
      }

      g.save();
      g.globalAlpha = Math.min(1, bovenDek);
      g.beginPath();
      g.moveTo(startX - 1.5, topY - 1.5);
      g.lineTo(startX + boogW + 1.5, topY - 1.5);
      g.lineTo(punten[punten.length - 1].xR, punten[punten.length - 1].yR - 0.3);
      for (let i = punten.length - 1; i >= 0; i--) { const p = punten[i]; g.quadraticCurveTo(p.xM, p.yM + 0.14, p.xL, p.yL); }
      g.closePath();
      g.clip();

      const glazuur = g.createLinearGradient(0, M[1] - 0.5, 0, snijRandY + 0.6);
      glazuur.addColorStop(0, "#b8a299"); glazuur.addColorStop(0.28, "#dfd5cb");
      glazuur.addColorStop(0.76, "#efe8e0"); glazuur.addColorStop(1, "#dad0c6");
      g.fillStyle = glazuur;
      g.fillRect(startX - 2, topY - 2, boogW + 4, (snijRandY - topY) + 4);

      for (let i = 0; i < naden.length; i++) {
        const naad = naden[i], isMidden = i === 3;
        const lijnG = g.createLinearGradient(0, M[1], 0, naad.yBot + 0.3);
        lijnG.addColorStop(0, "rgba(48, 19, 19, 0.08)");
        lijnG.addColorStop(0.45, `rgba(48, 19, 19, ${isMidden ? 0.24 : 0.17})`);
        lijnG.addColorStop(1, `rgba(42, 15, 16, ${isMidden ? 0.38 : 0.30})`);
        g.strokeStyle = lijnG; g.lineWidth = isMidden ? 0.48 : 0.40;
        g.beginPath(); g.moveTo(naad.x, topY); g.lineTo(naad.x, naad.yBot + 0.25); g.stroke();
        const straal = isMidden ? 1.1 : 0.9;
        const ng = g.createRadialGradient(naad.x, naad.yBot, 0.08, naad.x, naad.yBot - 0.35, straal * 1.5);
        ng.addColorStop(0, `rgba(42, 15, 16, ${isMidden ? 0.24 : 0.17})`); ng.addColorStop(1, "rgba(42, 15, 16, 0)");
        g.fillStyle = ng; g.fillRect(naad.x - straal * 1.6, M[1] - 1, straal * 3.2, bovenZichtH + 3);
      }

      const glans = g.createRadialGradient(M[0], snijRandY - bovenZichtH * 0.42, 0.5, M[0], snijRandY - bovenZichtH * 0.42, boogW * 0.26);
      glans.addColorStop(0, "rgba(255, 251, 246, 0.22)"); glans.addColorStop(1, "rgba(255, 251, 246, 0)");
      g.fillStyle = glans; g.fillRect(startX, M[1] - 1, boogW, bovenZichtH + 3);

      const hoekGrad = g.createLinearGradient(startX, 0, startX + boogW, 0);
      hoekGrad.addColorStop(0, "rgba(22, 6, 8, 0.82)"); hoekGrad.addColorStop(0.16, "rgba(22, 6, 8, 0.28)");
      hoekGrad.addColorStop(0.30, "rgba(22, 6, 8, 0.0)"); hoekGrad.addColorStop(0.70, "rgba(22, 6, 8, 0.0)");
      hoekGrad.addColorStop(0.84, "rgba(22, 6, 8, 0.28)"); hoekGrad.addColorStop(1, "rgba(22, 6, 8, 0.82)");
      g.fillStyle = hoekGrad; g.fillRect(startX - 2, topY - 2, boogW + 4, (snijRandY - topY) + 4);

      trekLipRand(1);
      g.strokeStyle = "rgba(20, 5, 7, 0.18)"; g.lineWidth = 4.4; g.stroke();
      g.strokeStyle = "rgba(20, 5, 7, 0.34)"; g.lineWidth = 2.6; g.stroke();
      g.strokeStyle = "rgba(20, 5, 7, 0.56)"; g.lineWidth = 1.4; g.stroke();
      g.restore();

      g.save();
      g.globalAlpha = Math.min(1, bovenDek);
      g.beginPath();
      g.moveTo(punten[punten.length - 1].xR, punten[punten.length - 1].yR - 0.3);
      for (let i = punten.length - 1; i >= 0; i--) { const p = punten[i]; g.quadraticCurveTo(p.xM, p.yM + 0.14, p.xL, p.yL); }
      g.strokeStyle = "rgba(38, 14, 15, 0.30)"; g.lineWidth = 0.46; g.stroke();
      g.restore();
    }

    g.strokeStyle = "rgba(30, 9, 11, 0.54)";
    g.lineWidth = 1.8;
    vlak(-0.15, 0.15);
    g.stroke();
    g.restore();
  }

  teken() {
    const L = this.leven;
    if (!this.klaar) return;
    this.beweegMond(L);
    this.teken2d(L);

    const gl = this.gl, c = this.c, U = this.u, d = this.doek;
    const r = Math.min(devicePixelRatio || 1, 2);
    const w = Math.round(d.clientWidth * r), h = Math.round(d.clientHeight * r);
    if (!w || !h) return;
    if (d.width !== w || d.height !== h) { d.width = w; d.height = h; }
    gl.viewport(0, 0, w, h);

    const W = this.isFoto ? 640 : 768, H = this.H;
    const V = c.vlak || [0, 0, W, H];
    const [mx, breed, onder, hoog] = c.kader || [W / 2, W, H, H];
    const s = Math.min(w / breed, h / hoog) * (this.isFoto ? 1.02 : 0.97) * (1 + this.leun);
    const px = w / 2 - mx * s, py = h - onder * s;
    this.schaal = [s, px, py, w, h];
    gl.clearColor(0, 0, 0, 0);
    gl.clear(gl.COLOR_BUFFER_BIT);

    gl.uniform1f(U.uFoto, this.isFoto ? 1 : 0);
    gl.uniform2f(U.uMaat, W, V[1] + V[3]);
    gl.uniform2f(U.uSchaal, s / w, s / h);
    gl.uniform2f(U.uPlek, px / w, py / h);
    gl.uniform2f(U.uGez, ...c.gez);
    gl.uniform2f(U.uStraal, ...c.straal);
    gl.uniform2f(U.uKop, ...c.kop);
    gl.uniform2f(U.uMond, c.mond[0], c.mond[1] + (this.isFoto ? 4 : 8));
    gl.uniform2f(U.uOogL, ...c.oogL);
    gl.uniform2f(U.uOogR, ...c.oogR);
    const oor = c.oren || [0, 0, 0, 0, 0, 0, 0, 0];
    gl.uniform4f(U.uOorL, ...oor.slice(0, 4));
    gl.uniform4f(U.uOorR, ...oor.slice(4));
    gl.uniform2f(U.uOor, -L.oor[0], L.oor[1]);
    const mv = this.mondVormShader || [0, 0, 0];
    gl.uniform3f(U.uMondVorm, mv[0], mv[1], mv[2]);
    const dicht = 1 - L.dicht;
    gl.uniform2f(U.uBlik, L.oog[0] * c.blik[0] * dicht, L.oog[1] * c.blik[1] * dicht);
    gl.uniform3f(
      U.uHoofd,
      L.h[0] * (this.isFoto ? 0.085 : 0.1) + this.hoofd[0],
      L.h[1] * (this.isFoto ? 0.075 : 0.085) + this.hoofd[1],
      L.h[2] * (this.isFoto ? 0.045 : 0.05) + this.hoofd[2]
    );
    gl.uniform1f(U.uNek, c.kin + (this.isFoto ? 22 : 20));
    gl.uniform1f(U.uKin, c.kin);
    gl.uniform1f(U.uKaak, Math.max(0, L.traag) * c.kaak * (this.isFoto ? (1 - 0.22 * this.vorm.spreid) : 1));
    gl.uniform1f(U.uBrauw, (L.br + this.wenk) * c.brauw);
    gl.uniform1f(U.uBrY, c.brY);
    gl.uniform1f(U.uAdem, L.adem * (this.isFoto ? 2.6 : 2.4));
    gl.uniform1f(U.uZwaai, L.zwaai * c.zwaai);
    gl.uniform1f(U.uOogMaat, c.oogMaat);

    const vast = () => {
      gl.bindBuffer(gl.ARRAY_BUFFER, this.vast);
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dVast);
      gl.vertexAttribPointer(this.aP, 2, gl.FLOAT, false, 0, 0);
      gl.disableVertexAttribArray(this.aQ);
      gl.vertexAttrib2f(this.aQ, 0, 0);
      gl.uniform1f(U.uEigen, 0);
    };
    vast();
    gl.disable(gl.BLEND);
    gl.bindTexture(gl.TEXTURE_2D, this.tP);
    gl.uniform4f(U.uVak, ...V);
    gl.drawElements(gl.TRIANGLES, this.n, gl.UNSIGNED_SHORT, 0);

    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
    gl.bindTexture(gl.TEXTURE_2D, this.tL);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, this.laag);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.uniform4f(U.uVak, ...this.vak);
    gl.drawElements(gl.TRIANGLES, this.n, gl.UNSIGNED_SHORT, 0);

    gl.disable(gl.BLEND);
    gl.bindTexture(gl.TEXTURE_2D, this.tP);
    gl.bindBuffer(gl.ARRAY_BUFFER, this.bM);
    gl.bufferData(gl.ARRAY_BUFFER, this.pM, gl.DYNAMIC_DRAW);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dM);
    gl.vertexAttribPointer(this.aP, 2, gl.FLOAT, false, 16, 0);
    gl.enableVertexAttribArray(this.aQ);
    gl.vertexAttribPointer(this.aQ, 2, gl.FLOAT, false, 16, 8);
    gl.uniform1f(U.uEigen, 1);
    gl.uniform4f(U.uVak, 0, 0, 1, 1);
    gl.drawElements(gl.TRIANGLES, this.nM, gl.UNSIGNED_SHORT, 0);
  }

  weg() {
    this.gl.getExtension("WEBGL_lose_context")?.loseContext();
  }
}
