// Van Nederlandse tekst naar mondstanden. De stem van het toestel geeft haar geluid niet door,
// dus de lippen volgen de letters. Elk meegedeeld woordbegin zet ze weer gelijk met de stem.
const KLANK = [
  ["sch", ["SS", 70], ["kk", 60]], ["ch", ["kk", 75]], ["ng", ["nn", 80]], ["sj", ["CH", 90]], ["tj", ["CH", 80]],
  ["ij", ["E", 90], ["I", 70]], ["ei", ["E", 90], ["I", 70]], ["ui", ["O", 85], ["U", 75]],
  ["ou", ["aa", 80], ["U", 80]], ["au", ["aa", 80], ["U", 80]], ["oe", ["U", 110]], ["eu", ["U", 140]], ["ie", ["I", 110]],
  ["aa", ["aa", 150]], ["ee", ["E", 80], ["I", 70]], ["oo", ["O", 150]], ["uu", ["U", 130]],
  ["a", ["aa", 90]], ["e", ["E", 75]], ["i", ["I", 75]], ["o", ["O", 90]], ["u", ["U", 80]], ["y", ["I", 80]],
  ["p", ["PP", 80]], ["b", ["PP", 75]], ["m", ["PP", 80]], ["f", ["FF", 80]], ["v", ["FF", 70]], ["w", ["FF", 65]],
  ["t", ["DD", 60]], ["d", ["DD", 60]], ["s", ["SS", 80]], ["z", ["SS", 75]], ["l", ["nn", 60]], ["n", ["nn", 60]],
  ["r", ["RR", 60]], ["j", ["I", 55]], ["k", ["kk", 65]], ["g", ["kk", 70]], ["c", ["kk", 65]], ["q", ["kk", 60]], ["x", ["kk", 50], ["SS", 60]],
  ["h", ["", 40]],
];
const EEN = "nul een twee drie vier vijf zes zeven acht negen tien elf twaalf dertien veertien vijftien zestien zeventien achttien negentien".split(" ");
const TIEN = ", ,twintig,dertig,veertig,vijftig,zestig,zeventig,tachtig,negentig".split(",");
export function getal(n) {
  if (n < 20) return EEN[n];
  if (n < 100) return (n % 10 ? EEN[n % 10] + "en" : "") + TIEN[n / 10 | 0];
  if (n < 1000) return (n >= 200 ? EEN[n / 100 | 0] : "") + "honderd" + (n % 100 ? getal(n % 100) : "");
  if (n < 1e6) return (n >= 2000 ? getal(n / 1000 | 0) : "") + "duizend" + (n % 1000 ? getal(n % 1000) : "");
  return String(n).split("").map(c => EEN[+c]).join(" ");
}
// Geeft een lijst van {v: mondstand, t: begin, d: duur, k: plaats in de tekst} en de totale duur in milliseconden.
export function mondstanden(tekst) {
  const uit = []; let t = 0;
  const erbij = (v, d, k) => { uit.push({v, t, d, k}); t += d; };
  for (const m of tekst.matchAll(/\d+|[\p{L}'’]+|[.,;:!?]/gu)) {
    const k = m.index;
    if (/[.,;:!?]/.test(m[0])) { erbij("", /[.!?]/.test(m[0]) ? 350 : 200, k); continue; }
    const w = (/\d/.test(m[0]) ? getal(+m[0]) : m[0]).toLowerCase().normalize("NFD").replace(/[\u0300-\u036f'’]/g, "");
    for (let i = 0; i < w.length;) {
      const r = KLANK.find(r => w.startsWith(r[0], i));
      if (!r) { i++; continue; }
      if (i && r[0].length === 1 && w[i] === w[i - 1]) { i++; continue; }  // "nn" klinkt als een "n"
      // De doffe e op het einde van een woord is kort en klein.
      const dof = r[0] === "e" && i > 0 && /^e[nrl]?$/.test(w.slice(i));
      for (const [v, d] of r.slice(1)) erbij(dof ? "e" : v, dof ? 55 : d, k);
      i += r[0].length;
    }
    erbij("", 15, k);
  }
  return {rij: uit, duur: t};
}
