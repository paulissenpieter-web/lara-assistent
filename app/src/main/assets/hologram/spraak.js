// Houdt bij welke klank er nu klinkt. Beide versies van Lara gebruiken dit.
import { mondstanden } from "./mond.js";
import { zacht } from "./leven.js";
const KLINKER = new Set(["aa", "E", "e", "I", "O", "U"]);
export class Spraak {
  constructor() { this.nu = null; this.tempo = 1; this.nadruk = 0; this.praat = 0; }
  zeg(tekst) { const m = mondstanden(tekst); let woord = -1, eerste = true;
    // niet elke lettergreep gaat even ver open: de eerste klinker van een woord het verst, met wat toeval
    for (const r of m.rij) { if (r.k !== woord) { woord = r.k; eerste = true; } r.kr = .84 + Math.random() * .14; if (KLINKER.has(r.v)) { if (eerste) r.kr += .2; eerste = false; } }
    this.nu = {...m, p: 0, aan: performance.now()}; }
  // Sommige stemmen melden alle woorden al bij het begin. Dan zou de mond naar het einde springen en stilvallen,
  // dus een woord dat onmogelijk al kan klinken, telt niet mee.
  woord(k) { const s = this.nu, r = s && s.rij.find(r => r.k >= k); if (r && r.t < 600 + 2.2 * (performance.now() - s.aan)) { s.p = r.t; this.nadruk = 1; } }
  klaar() {
    const s = this.nu; if (!s) return; const echt = performance.now() - s.aan;
    if (s.stem && !s.weer && s.duur > 600 && echt > 400) this.tempo = Math.min(1.8, Math.max(.55, .4 * this.tempo + .6 * s.duur / echt));  // leer hoe snel deze stem praat
    this.nu = null;
  }
  stap(dt) {
    const k = {}, s = this.nu; let straks = null, kracht = 1; this.nadruk *= Math.exp(-dt * 5); this.praat += ((s ? 1 : 0) - this.praat) * (1 - Math.exp(-dt * 5));
    if (s) {
      s.p += dt * 1000 * this.tempo; const p = s.p + 50;  // de mond loopt een fractie voor op de klank, zoals bij mensen
      for (const r of s.rij) { if (r.t > p + 60) break; if (!r.v || r.t + r.d < p - 60) continue; const w = zacht((p - r.t + 32) / 55) * zacht((r.t + r.d + 32 - p) / 55); k[r.v] = Math.max(k[r.v] || 0, w); if (w > .5) kracht = r.kr; }
      const n = s.rij.find(r => r.t > p && KLINKER.has(r.v)); if (n && n.t - p < 170) straks = {v: n.v, deel: 1 - (n.t - p) / 170};
    }
    return {k, praat: this.praat, nadruk: this.nadruk, straks, kracht};
  }
}
