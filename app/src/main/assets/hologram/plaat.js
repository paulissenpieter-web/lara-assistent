// Proef: als plaat.js in de assistent, maar doorzichtig, en met houding (hoofd, leunen, wenkbrauwen) van buitenaf.
// Laat een geschilderde of getekende plaat leven: hoofd, kaak, wenkbrauwen, blik en haar vervormen de plaat zelf,
// oogleden komen erbovenop. De mond is die van de tekening zelf: ze wordt op de liplijn doorgeknipt en gaat open.
import { Leven, zacht } from "./leven.js";
const KOP = `precision highp float; attribute vec2 p, q; varying vec2 u; uniform vec2 uMaat, uSchaal, uPlek, uGez, uStraal, uKop, uMond, uOogL, uOogR, uBlik; uniform vec3 uHoofd; uniform vec4 uVak; uniform vec4 uOorL, uOorR; uniform vec2 uOor; uniform float uEigen, uNek, uKin, uKaak, uBrauw, uBrY, uAdem, uZwaai, uOogMaat;
float bol(vec2 p, vec2 c, vec2 r){ vec2 d=(p-c)/r; return exp(-dot(d,d)); }
vec2 oor(vec2 p, vec4 o, float h){ vec2 d=(p-o.xy)/o.zw; float w=o.z>0. ? (1.-smoothstep(.55,1.15,length(d)))*h : 0.; vec2 v=vec2(o.x,o.y+o.w); vec2 k=p-v; float c=cos(w),s=sin(w); return vec2(c*k.x-s*k.y,s*k.x+c*k.y)-k; }
vec2 beweeg(vec2 p){ vec2 q=p; q+=oor(p,uOorL,uOor.x)+oor(p,uOorR,uOor.y);
  float bx=(p.x-uMond.x)/(uGez.x*1.05); q.y+=uKaak*smoothstep(uMond.y-4.,uKin-14.,p.y)*(1.-smoothstep(uKin+4.,uKin+90.,p.y))*exp(-bx*bx*bx*bx);
  q.y-=uBrauw*(bol(p,vec2(uOogL.x,uBrY),vec2(uGez.x*.42,uGez.x*.16))+bol(p,vec2(uOogR.x,uBrY),vec2(uGez.x*.42,uGez.x*.16)));
  q+=uBlik*(bol(p,uOogL,vec2(uOogMaat))+bol(p,uOogR,vec2(uOogMaat)));
  vec2 d=(p-uKop)/uStraal; float w=(1.-smoothstep(.70,1.18,length(d)))*(1.-smoothstep(uKin-10.,uKin+uGez.y*.75,p.y));
  vec2 e=(p-uKop)/(uGez*1.12); float z=.62*uGez.x*sqrt(max(0.,1.-dot(e,e)));
  q.x+=w*z*sin(uHoofd.x); q.y+=w*z*sin(uHoofd.y);
  vec2 k=q-vec2(uKop.x,uNek); float c=cos(uHoofd.z),s=sin(uHoofd.z); q=mix(q,vec2(uKop.x,uNek)+vec2(c*k.x-s*k.y,s*k.x+c*k.y),w);
  q+=vec2(uHoofd.x*26.,uHoofd.y*18.)*w;
  q.x+=uZwaai*smoothstep(uKop.y,uKin+60.,p.y)*(1.-smoothstep(uKin+90.,uKin+300.,p.y))*smoothstep(uGez.x*.8,uGez.x*1.5,abs(p.x-uKop.x));
  q.y-=uAdem*smoothstep(uKin+20.,uKin+140.,p.y)*(1.-smoothstep(uMaat.y-90.,uMaat.y,p.y)); return q; }
void main(){ vec2 a=uVak.xy+p*uVak.zw, b=beweeg(a)*uSchaal+uPlek; u=mix(p,q,uEigen); gl_Position=vec4(b.x*2.-1.,1.-b.y*2.,0.,1.); }`;
const VERF = `precision mediump float; varying vec2 u; uniform sampler2D t; void main(){ gl_FragColor=texture2D(t,u); }`;

// Alles in beeldpunten van de plaat (768 x 960).
export const PLATEN = {
  tekenfilm: {hoogte: 1280, kader: [392, 860, 1200, 1230], gez: [165, 190], kop: [394, 385], straal: [330, 370], mond: [394, 490, 2.02, 1.42], kin: 572, kaak: 9, brY: 283, brauw: 9, oogL: [306, 372], oogR: [480, 372], oogMaat: 34, blik: [7, 3.5], zwaai: 5,
    lid: [{a: [248, 368], b: [347, 388], x: 296, boven: 285, onder: 446, huid: "#e48f6b", plooi: "#c66d4c", rand: "#1a0e0b", dik: 7}, {a: [439, 390], b: [534, 368], x: 488, boven: 285, onder: 446, huid: "#e48f6b", plooi: "#c66d4c", rand: "#1a0e0b", dik: 7}],
    lijn: [334,481, 340,486, 350,492, 360,495, 372,497.5, 394,499, 412,497, 425,494, 438,489, 444,484, 449,480], op: 7, neer: 33, lip: [14, 34, 19, 74], binnen: {boven: "#3f110d", onder: "#742219", tand: "#fcefdc", tong: "#cf6150", inkt: 0}},
  aquarel: {hoogte: 1120, kader: [412, 790, 1040, 1065], gez: [92, 135], kop: [388, 285], straal: [185, 260], mond: [386, 354, 1.52, 1.16], kin: 422, kaak: 6, brY: 243, brauw: 5, oogL: [336, 267], oogR: [434, 264], oogMaat: 13, blik: [2.4, 1.2], zwaai: 5,
    lid: [{a: [307, 273], b: [361, 273], x: 334, boven: 238, onder: 285, huid: "#fbe6d2", plooi: "#d9a37e", rand: "#17110f", dik: 3.4}, {a: [405, 273], b: [462, 263], x: 434, boven: 236, onder: 283, huid: "#fdf4e8", plooi: "#d9a37e", rand: "#17110f", dik: 3.4}],
    lijn: [346,358, 351,360, 357,361.3, 370,360, 387,360.8, 400,359.6, 415,360, 421,358.5, 427,356], rek: .4, tuit: .62, rondte: 1.15, zak: 4, tanden: .62, op: 5, neer: 28, lip: [13, 25, 25, 62], binnen: {boven: "#1d0f0f", onder: "#6b2f2a", tand: "#fffdf5", tong: "#d98472", inkt: 1}},
  // vlak: welk stuk de tekening beslaat, als ze groter is dan 768 bij hoogte
  kat: {vlak: [-96, 60, 960, 1120], kader: [384, 1000, 1070, 1010], gez: [300, 270], kop: [388, 420], straal: [390, 370], mond: [389, 512, 2.4, 1.4], kin: 625, kaak: 9, brY: 312, brauw: 7, oogL: [300, 387], oogR: [480, 387], oogMaat: 36, blik: [7, 4], zwaai: 3, oren: [205, 215, 100, 115, 570, 215, 100, 115],
    lidplek: [200, 310], lid: [{a: [226, 386], b: [337, 386], x: 281, boven: 336, onder: 434, rond: [281, 386, 55, 49], rand: "#4a200c", dik: 5}, {a: [444, 386], b: [551, 386], x: 497, boven: 336, onder: 434, rond: [497, 386, 54, 49], rand: "#4a200c", dik: 5}],
    lijn: [326.5,504.0, 340,509.8, 350,513.0, 362,515.0, 375,511.5, 383,506.2, 388.5,502.0, 394,506.2, 402,511.5, 415,515.0, 427,513.0, 437,509.8, 450.5,504.0], op: 4, neer: 44, rek: .3, tuit: .5, rondte: 1.15, lip: [8, 36, 34, 105], hoektand: [.25, 5, 15], binnen: {boven: "#2b0b0d", onder: "#7d2a2d", tand: "#fff8ec", tong: "#ef8d88", inkt: 0}},
  strip: {vlak: [-112, -20, 992, 1420], kader: [384, 1030, 1320, 1330], gez: [165, 195], kop: [400, 400], straal: [270, 350], mond: [401, 500, 2.5, 1.62], kin: 612, kaak: 9, brY: 297, brauw: 8, oogL: [317, 340], oogR: [483, 337], oogMaat: 17, blik: [3.6, 1.6], zwaai: 3,
    lid: [{a: [273, 341], b: [356, 350], x: 315, boven: 291, onder: 372, huid: "#d99368", plooi: "#5a3024", rand: "#0b0808", dik: 5}, {a: [445, 349], b: [529, 336], x: 486, boven: 291, onder: 372, huid: "#b8705c", plooi: "#3d201a", rand: "#0b0808", dik: 5}],
    lijn: [325,490, 334,493, 344,499, 352,501, 375,500.5, 390,503, 405,505, 420,502, 440,501, 455,499, 465,494, 474,485], op: 6, neer: 36, lip: [17, 34, 43, 104], binnen: {boven: "#070505", onder: "#160a0a", tand: "#f7e5c8", tong: "#93403a", inkt: 1.8}},
};
export class Plaat {
  constructor(doek, naam, beeld, lid) {
    this.doek = doek; this.c = PLATEN[naam]; this.H = this.c.hoogte || 960; this.leven = new Leven(); this.klaar = false; this.zoom = 1; this.hoofd = [0, 0, 0]; this.leun = 0; this.wenk = 0;
    const gl = this.gl = doek.getContext("webgl", {alpha: true, antialias: true, powerPreference: "low-power"}); if (!gl) throw new Error("dit toestel heeft geen WebGL");
    const P = this.P = gl.createProgram(); for (const [s, b] of [[gl.VERTEX_SHADER, KOP], [gl.FRAGMENT_SHADER, VERF]]) { const x = gl.createShader(s); gl.shaderSource(x, b); gl.compileShader(x); if (!gl.getShaderParameter(x, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(x)); gl.attachShader(P, x); }
    gl.linkProgram(P); gl.useProgram(P); this.u = new Proxy({}, {get: (o, k) => k in o ? o[k] : o[k] = gl.getUniformLocation(P, k)});
    const X = 72, Y = 90, v = [], d = []; for (let y = 0; y <= Y; y++) for (let x = 0; x <= X; x++) v.push(x / X, y / Y);
    for (let y = 0; y < Y; y++) for (let x = 0; x < X; x++) { const a = y * (X + 1) + x, b = a + X + 1; d.push(a, b, a + 1, a + 1, b, b + 1); } this.n = d.length;
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(v), gl.STATIC_DRAW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer()); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(d), gl.STATIC_DRAW);
    const a = gl.getAttribLocation(P, "p"); gl.enableVertexAttribArray(a); gl.vertexAttribPointer(a, 2, gl.FLOAT, false, 0, 0);
    this.vast = gl.getParameter(gl.ARRAY_BUFFER_BINDING); this.dVast = gl.getParameter(gl.ELEMENT_ARRAY_BUFFER_BINDING); this.aP = a; this.aQ = gl.getAttribLocation(P, "q"); this.maakMond();
    // Laag met de binnenkant van de mond en de oogleden, net groot genoeg voor het gezicht.
    const c = this.c, x0 = Math.min(c.lid[0].a[0], c.mond[0] - 32 * c.mond[2]) - 14, x1 = Math.max(c.lid[1].b[0], c.mond[0] + 32 * c.mond[2]) + 14, y0 = c.lid[0].boven - 4, y1 = c.kin + 20; this.vak = [x0, y0, x1 - x0, y1 - y0];
    this.laag = document.createElement("canvas"); this.f = c.gez[0] < 120 ? 2.4 : 1.6; this.laag.width = Math.ceil(this.vak[2] * this.f); this.laag.height = Math.ceil(this.vak[3] * this.f); this.g = this.laag.getContext("2d");
    this.tP = this.textuur(); this.tL = this.textuur();
    if (lid) { const i = new Image(); i.onload = () => this.lid = i; i.src = lid; }
    this.laden = new Promise((ok, fout) => { const i = new Image(); i.onload = () => { gl.bindTexture(gl.TEXTURE_2D, this.tP); gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, i); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false); this.klaar = true; ok(); }; i.onerror = () => fout(new Error("de tekening laadde niet")); i.src = beeld; });
  }
  textuur() { const gl = this.gl, t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t); for (const [k, v] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, k, v); return t; }
  // Twee roosters, boven en onder de liplijn. In rust liggen ze precies op de tekening.
  maakMond() {
    const c = this.c, l = c.lijn, N = this.N = 56, K = this.K = 16, a = l[0], b = l[l.length - 2], cx = (a + b) / 2, hw = (b - a) / 2, x0 = cx - hw * 1.75, x1 = cx + hw * 1.75; this.mm = {cx, hw}; this.kolom = [];
    const lijn = x => { if (x <= a) return l[1]; if (x >= b) return l[l.length - 1]; let i = 0; while (l[i + 2] < x) i += 2; return l[i + 1] + (l[i + 3] - l[i + 1]) * (x - l[i]) / (l[i + 2] - l[i]); };
    // de hoeken moeten in het rooster zitten, anders scheurt de lip naast de mond
    for (let i = 0; i <= N; i++) { const t = i / N, x = t < .15 ? x0 + (a - x0) * t / .15 : t > .85 ? b + (x1 - b) * (t - .85) / .15 : a + (b - a) * (t - .15) / .7; this.kolom.push([x, (lijn(x - 2) + 2 * lijn(x) + lijn(x + 2)) / 4]); }
    const d = []; for (const o of [0, (N + 1) * (K + 1)]) for (let y = 0; y < K; y++) for (let x = 0; x < N; x++) { const p = o + y * (N + 1) + x, q = p + N + 1; d.push(p, q, p + 1, p + 1, q, q + 1); }
    const gl = this.gl; this.nM = d.length; this.dM = gl.createBuffer(); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dM); gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, new Uint16Array(d), gl.STATIC_DRAW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dVast);
    this.pM = new Float32Array((N + 1) * (K + 1) * 8); this.bM = gl.createBuffer(); this.rand = [];
  }
  beweegMond(L) {
    const c = this.c, V = c.vlak || [0, 0, 768, this.H], {cx, hw} = this.mm, [, br, rond, , bijt, knijp] = L.m, o = L.open, na = Math.max(0, L.traag), dikte = .24 * rond - .16 * Math.min(1, o) - .3 * knijp, hoek = -(L.lach - .7) * 1.6, [lb, hb, lo, ho] = c.lip, w = Math.max(.5, 1 + (br - 1.06) * (br > 1.06 ? c.rek ?? .85 : c.tuit ?? .85)), v = this.pM, N = this.N, K = this.K; let i = 0; this.rand = []; this.gat = o * (c.op + c.neer);
    const val = (y, lip, eind) => 1 - zacht((y - lip) / (eind - lip));
    for (const onder of [0, 1]) for (let r = 0; r <= K; r++) for (let k = 0; k <= N; k++) {
      const [x, s] = this.kolom[k], q = (x - cx) / hw, open = Math.abs(q) < 1 ? Math.pow(1 - Math.pow(Math.abs(q), (c.rondte ? 2 : 2.3) + rond), c.rondte || .85) : 0, af = r / K * (onder ? ho : hb), y = onder ? s + af : s - af;
      const g = 1 - zacht((Math.abs(q) - 1) / .34), d = val(af, onder ? lo : lb, onder ? ho : hb), dx = onder ? val(af, lo * .8, lo + (ho - lo) * .6) : d;
      // dikte van de lip: ze rekt uit als de mond opengaat, wordt voller bij oe en oo, en platter bij p, b en m
      const lip = onder ? lo : lb, vol = Math.min(af, lip) * dikte * d * (1 - .5 * Math.min(1, q * q)), los = onder ? o + (na - o) * zacht(af / (lip * 1.1)) : o, kant = 1 + L.scheef * .16 * q;
      const dy = onder ? d * kant * (open * los * c.neer * (1 - .35 * bijt) - open * knijp * 1.6 - open * bijt * 3) + vol : -d * (open * o * c.op * (1 + rond * .5) - open * knijp * 1.2) - vol;
      const nx = cx + (x - cx) * (1 + (w - 1) * g * dx), ny = y + dy + ((c.zak || 0) * o * Math.min(1, q * q) + (hoek + L.scheef * q) * Math.min(1, q * q)) * g * d;
      v[i++] = nx; v[i++] = ny; v[i++] = (x - V[0]) / V[2]; v[i++] = (y - V[1]) / V[3]; if (!r && Math.abs(q) <= 1.001) { const n = k; if (onder) this.rand.find(z => z[3] === n)[2] = ny; else this.rand.push([nx, ny, ny, n]); }
    }
  }
  set kijk(v) { this.leven.kijk = v; }
  teken2d(L) {
    const g = this.g, c = this.c; g.setTransform(1, 0, 0, 1, 0, 0); g.clearRect(0, 0, this.laag.width, this.laag.height); g.setTransform(this.f, 0, 0, this.f, -this.vak[0] * this.f, -this.vak[1] * this.f); g.lineCap = g.lineJoin = "round";
    // oogleden: de huid zakt over het oog, met de wimperrand onderaan
    if (L.dicht > .02) for (const l of c.lid) {
      if (l.rond && this.lid) {  // een rond oog: de vacht van boven het oog schuift eroverheen
        const [x, y, rx, ry] = l.rond, top = y - ry, bodem = y + ry * .55, h = top + (bodem - top) * L.dicht, bol = ry * (L.dicht - .45) * .9, dik = l.dik * (.6 + .5 * L.dicht);
        const rand = () => { g.moveTo(x - rx - 5, h - bol * .6); g.quadraticCurveTo(x, h + bol * 1.4, x + rx + 5, h - bol * .6); };
        g.save(); g.beginPath(); g.ellipse(x, y, rx + 7, ry + 7, 0, 0, 7); g.clip(); g.save(); g.beginPath();
        if (L.dicht < .9) { rand(); g.lineTo(x + rx + 9, top - 9); g.lineTo(x - rx - 9, top - 9); g.closePath(); g.clip(); }  // helemaal dicht: het hele oog is vacht
        g.drawImage(this.lid, c.lidplek[0], c.lidplek[1]); g.restore(); g.beginPath(); rand(); g.strokeStyle = l.rand; g.lineWidth = dik; g.stroke(); g.restore(); continue;
      }
      const y = l.boven + (l.onder - l.boven) * L.dicht, m = l.dik * .55; g.beginPath(); g.moveTo(l.a[0] - m, l.a[1] - m); g.quadraticCurveTo(l.x, l.boven - 2 - l.dik * 1.6, l.b[0] + m, l.b[1] - m); g.quadraticCurveTo(l.x, y, l.a[0] - m, l.a[1] - m); g.fillStyle = l.huid; g.fill();
      g.beginPath(); g.moveTo(...l.a); g.quadraticCurveTo(l.x, y, ...l.b); g.strokeStyle = l.rand; g.lineWidth = l.dik; g.stroke();
      if (L.dicht > .4) { const q = .22, h = l.boven + (l.onder - l.boven) * .30, ax = l.a[0] + (l.x - l.a[0]) * q, bx = l.b[0] - (l.b[0] - l.x) * q; g.globalAlpha = (L.dicht - .4) / .6; g.beginPath(); g.moveTo(ax, l.a[1] - (l.a[1] - h) * .42); g.quadraticCurveTo(l.x, h, bx, l.b[1] - (l.b[1] - h) * .42); g.strokeStyle = l.plooi; g.lineWidth = l.dik * .4; g.stroke(); g.globalAlpha = 1; }
    }
    // binnenkant van de mond, tussen de twee lipranden
    if (this.gat < .6) return; const B = c.binnen, R = this.rand, n = R.length - 1, w = R[n][0] - R[0][0], M = R[n >> 1], hoog = Math.max(0, M[2] - M[1]);
    const vlak = (a, b) => { g.beginPath(); R.forEach((r, i) => g[i ? "lineTo" : "moveTo"](r[0], r[1] + a)); for (let i = n; i >= 0; i--) g.lineTo(R[i][0], R[i][2] + b); g.closePath(); };
    g.save(); vlak(-1.5, 1.5); g.clip(); const v = g.createLinearGradient(0, M[1], 0, M[2]); v.addColorStop(0, B.boven); v.addColorStop(1, B.onder); g.fillStyle = v; g.fillRect(R[0][0], c.mond[1] - 60, w, 160);
    const tong = Math.max(.25, L.m[3]) * Math.max(0, hoog) * .55; g.fillStyle = B.tong; g.beginPath(); g.ellipse(M[0], M[2] + hoog * .10, w * .27, tong, 0, 0, 7); g.fill(); if (B.inkt > 1) { g.strokeStyle = B.boven; g.lineWidth = B.inkt; g.stroke(); }
    if (c.hoektand) {
      const z = zacht((hoog / c.neer - .12) / .3); g.fillStyle = B.tand; for (const q of [-1, 1]) { const i = Math.round(n / 2 + q * n * c.hoektand[0]), b = c.hoektand[1], l = c.hoektand[2] * z, x = R[i][0], y = R[i][1] - 3; g.beginPath(); g.moveTo(x - b, y); g.quadraticCurveTo(x - b * .5, y + l * .7, x, y + l + 3); g.quadraticCurveTo(x + b * .5, y + l * .7, x + b, y); g.closePath(); g.fill(); }
      return g.restore();
    }
    // tanden: een rustige boog, en pas zichtbaar als de mond ver genoeg open is
    const th = (c.tanden ?? 1) * Math.min(hoog * .46, c.neer * .30) * (1 - .6 * L.m[2]) * zacht((hoog / c.neer - .10) / .22), boog = (i, y) => { const q = 2 * i / n - 1; return (R[0][1] + R[n][1]) / 2 + (R[n][1] - R[0][1]) / 2 * q + (y - (R[0][1] + R[n][1]) / 2) * (1 - q * q); };
    if (th > .8) { g.beginPath(); for (let i = 0; i <= n; i++) g[i ? "lineTo" : "moveTo"](R[i][0], R[i][1] - 3); for (let i = n; i >= 0; i--) { const q = 2 * i / n - 1, h = th * 1.5 * Math.max(0, 1 - Math.pow(Math.abs(q) / .86, 4)); g.lineTo(R[i][0], h ? Math.min(boog(i, M[1] + th), R[i][1] + h) : R[i][1] - 3); } g.closePath(); g.fillStyle = B.tand; g.fill();
    if (B.inkt > 1) { g.strokeStyle = B.boven; g.lineWidth = B.inkt; g.stroke(); } } g.restore();
  }
  teken() {
    const L = this.leven; if (!this.klaar) return; this.beweegMond(L); this.teken2d(L);
    const gl = this.gl, c = this.c, U = this.u, d = this.doek, r = Math.min(devicePixelRatio || 1, 2), w = Math.round(d.clientWidth * r), h = Math.round(d.clientHeight * r); if (!w || !h) return; if (d.width !== w || d.height !== h) { d.width = w; d.height = h; } gl.viewport(0, 0, w, h);
    const W = 768, H = this.H, V = c.vlak || [0, 0, W, H], [mx, breed, onder, hoog] = c.kader || [384, 768, 960, 960], s = Math.min(w / breed, h / hoog) * .97 * (1 + this.leun), px = w / 2 - mx * s, py = h - onder * s; this.schaal = [s, px, py, w, h]; gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT);
    gl.uniform2f(U.uMaat, W, V[1] + V[3]); gl.uniform2f(U.uSchaal, s / w, s / h); gl.uniform2f(U.uPlek, px / w, py / h); gl.uniform2f(U.uGez, ...c.gez); gl.uniform2f(U.uStraal, ...c.straal); gl.uniform2f(U.uKop, ...c.kop); gl.uniform2f(U.uMond, c.mond[0], c.mond[1] + 8); gl.uniform2f(U.uOogL, ...c.oogL); gl.uniform2f(U.uOogR, ...c.oogR);
    const oor = c.oren || [0, 0, 0, 0, 0, 0, 0, 0]; gl.uniform4f(U.uOorL, ...oor.slice(0, 4)); gl.uniform4f(U.uOorR, ...oor.slice(4)); gl.uniform2f(U.uOor, -L.oor[0], L.oor[1]);
    const dicht = 1 - L.dicht; gl.uniform2f(U.uBlik, L.oog[0] * c.blik[0] * dicht, L.oog[1] * c.blik[1] * dicht); gl.uniform3f(U.uHoofd, L.h[0] * .1 + this.hoofd[0], L.h[1] * .085 + this.hoofd[1], L.h[2] * .05 + this.hoofd[2]); gl.uniform1f(U.uNek, c.kin + 20); gl.uniform1f(U.uKin, c.kin); gl.uniform1f(U.uKaak, Math.max(0, L.traag) * c.kaak); gl.uniform1f(U.uBrauw, (L.br + this.wenk) * c.brauw); gl.uniform1f(U.uBrY, c.brY); gl.uniform1f(U.uAdem, L.adem * 2.4); gl.uniform1f(U.uZwaai, L.zwaai * c.zwaai); gl.uniform1f(U.uOogMaat, c.oogMaat);
    const vast = () => { gl.bindBuffer(gl.ARRAY_BUFFER, this.vast); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dVast); gl.vertexAttribPointer(this.aP, 2, gl.FLOAT, false, 0, 0); gl.disableVertexAttribArray(this.aQ); gl.vertexAttrib2f(this.aQ, 0, 0); gl.uniform1f(U.uEigen, 0); };
    vast(); gl.disable(gl.BLEND); gl.bindTexture(gl.TEXTURE_2D, this.tP); gl.uniform4f(U.uVak, ...V); gl.drawElements(gl.TRIANGLES, this.n, gl.UNSIGNED_SHORT, 0);
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); gl.bindTexture(gl.TEXTURE_2D, this.tL); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, this.laag); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    gl.uniform4f(U.uVak, ...this.vak); gl.drawElements(gl.TRIANGLES, this.n, gl.UNSIGNED_SHORT, 0);
    // de lippen van de tekening zelf, over de binnenkant heen
    {
      gl.disable(gl.BLEND); gl.bindTexture(gl.TEXTURE_2D, this.tP); gl.bindBuffer(gl.ARRAY_BUFFER, this.bM); gl.bufferData(gl.ARRAY_BUFFER, this.pM, gl.DYNAMIC_DRAW); gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.dM);
      gl.vertexAttribPointer(this.aP, 2, gl.FLOAT, false, 16, 0); gl.enableVertexAttribArray(this.aQ); gl.vertexAttribPointer(this.aQ, 2, gl.FLOAT, false, 16, 8); gl.uniform1f(U.uEigen, 1); gl.uniform4f(U.uVak, 0, 0, 1, 1); gl.drawElements(gl.TRIANGLES, this.nM, gl.UNSIGNED_SHORT, 0);
    }
  }
  weg() { this.gl.getExtension("WEBGL_lose_context")?.loseContext(); }
}
