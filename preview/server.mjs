import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const hier = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(hier, '..');
const POORT = Number(process.env.PORT || 3000);
const HOST = '0.0.0.0';

const DOCS = ['HANDOFF.md', 'AGENTS.md', 'DECISIONS.md', 'CLAUDE.md', 'LEESMIJ.md'];

const HOLO_UITBREIDING_DIR = path.join(root, 'hologram-nieuw', 'holo-uitbreiding');
const HOLO_NIEUW_DIR = path.join(root, 'hologram-nieuw', 'lara-hologram-4modellen (2)', 'holo-assets');
const HOLO_APP_DIR = path.join(root, 'app', 'src', 'main', 'assets', 'hologram');
const HOLO_JS_TOEGESTAAN = new Set(['spraak.js', 'leven.js', 'mond.js']);
const HOLO_BESTAAND_TOEGESTAAN = new Set(['kat.webp', 'tekenfilm.webp']);
const HOLO_WEBP_PATROON = /^[a-z]+\.webp$/;

function stuurBestand(res, volledigPad, mime, cache = 'public, max-age=3600') {
  try {
    const data = fs.readFileSync(volledigPad);
    res.writeHead(200, {
      'Content-Type': mime,
      'Content-Length': String(data.length),
      'Cache-Control': cache,
      'X-Content-Type-Options': 'nosniff',
    });
    res.end(data);
  } catch {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Bestand niet gevonden.');
  }
}

const DOWNLOADS = [
  { pad: 'versie.properties', groep: 'code', status: 'Gewijzigd', uitleg: 'App-versie verhoogd naar 2.8 (code 19)' },
  { pad: 'app/src/main/java/be/assistent/app/Documenten.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Foto-scan (max 1000), schrijftoestemming, slaOp() en max 50 MB' },
  { pad: 'app/src/main/java/be/assistent/app/Keuzes.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Onthoudt gekozen documentmappen en synchronisatiestatus' },
  { pad: 'app/src/main/java/be/assistent/app/Server.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Streamende uploadBestand() en haalBestand() met voortgang (max 50 MB)' },
  { pad: 'app/src/main/java/be/assistent/app/Opdracht.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Capability document_bewaar, actie bewaar en live voortgang' },
  { pad: 'app/src/main/java/be/assistent/app/PaginaBrug.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Stuurt live documentvoortgang door naar de chatpagina' },
  { pad: 'app/src/main/java/be/assistent/app/InstellingenActivity.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Vraagt ook schrijftoestemming bij het kiezen van een map' },
  { pad: 'app/src/main/java/be/assistent/app/HoofdActivity.java', groep: 'code', status: 'Gewijzigd', uitleg: 'Werkt de documentlijst stil op de achtergrond bij' },
  { pad: 'server/assistent.py', groep: 'code', status: 'Gewijzigd', uitleg: 'UITGAVE 57: +-upload voor documenten/foto’s (50 MB), lokale fotoanalyse en live voortgangsbalk' },
  { pad: 'HANDOFF.md', groep: 'docs', status: 'Gewijzigd', uitleg: 'Overdracht bijgewerkt naar app 2.8 / UITGAVE 57' },
  { pad: 'DECISIONS.md', groep: 'docs', status: 'Gewijzigd', uitleg: 'Ontwerpbesluit D12 voor documentverwerking toegevoegd' },
];
const DOWNLOAD_MAP = new Map(DOWNLOADS.map((d) => [d.pad, d]));

function leesTekst(rel) {
  const pad = path.join(root, rel);
  try {
    return fs.readFileSync(pad, 'utf8');
  } catch {
    return '';
  }
}

function leesVersies() {
  const vp = leesTekst('versie.properties');
  const code = vp.match(/^code=(\d+)/m)?.[1] ?? '?';
  const naam = vp.match(/^naam=(.+)/m)?.[1]?.trim() ?? '?';

  const srvPad = path.join(root, 'server/assistent.py');
  let uitgave = '?';
  let model = '?';
  let bekend = [];
  try {
    const fd = fs.openSync(srvPad, 'r');
    const buf = Buffer.alloc(6000);
    const n = fs.readSync(fd, buf, 0, buf.length, 0);
    fs.closeSync(fd);
    const kop = buf.toString('utf8', 0, n);
    uitgave = kop.match(/^UITGAVE\s*=\s*(\d+)/m)?.[1] ?? '?';
    model = kop.match(/MODEL\s*=\s*os\.environ\.get\([^,]+,\s*"([^"]+)"\)/)?.[1] ?? '?';
    const blok = kop.match(/BEKENDE_MODELLEN\s*=\s*\{([\s\S]*?)\}/)?.[1] ?? '';
    bekend = [...blok.matchAll(/"([^"]+)":\s*\("([^"]+)",\s*"([^"]*)"\)/g)].map((m) => ({
      id: m[1],
      naam: m[2],
      grootte: m[3],
    }));
  } catch {
    // alleen lezen
  }

  return { appCode: code, appNaam: naam, serverUitgave: uitgave, actiefModel: model, modellen: bekend };
}

function ontsnap(s) {
  return String(s)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

function inlineMd(tekst) {
  let out = ontsnap(tekst);
  out = out.replace(/`([^`]+)`/g, '<code>$1</code>');
  out = out.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
  return out;
}

function renderMd(md) {
  const regels = md.replace(/\r\n/g, '\n').split('\n');
  const html = [];
  let inCode = false;
  let inLijst = false;

  const sluitLijst = () => {
    if (inLijst) {
      html.push('</ul>');
      inLijst = false;
    }
  };

  for (const r of regels) {
    if (r.startsWith('```')) {
      sluitLijst();
      if (!inCode) {
        html.push('<pre><code>');
        inCode = true;
      } else {
        html.push('</code></pre>');
        inCode = false;
      }
      continue;
    }
    if (inCode) {
      html.push(ontsnap(r) + '\n');
      continue;
    }
    if (r.trim() === '---') {
      sluitLijst();
      html.push('<hr>');
      continue;
    }
    if (r.startsWith('### ')) {
      sluitLijst();
      html.push(`<h3>${inlineMd(r.slice(4))}</h3>`);
    } else if (r.startsWith('## ')) {
      sluitLijst();
      html.push(`<h2>${inlineMd(r.slice(3))}</h2>`);
    } else if (r.startsWith('# ')) {
      sluitLijst();
      html.push(`<h1>${inlineMd(r.slice(2))}</h1>`);
    } else if (/^\s*[-*]\s+/.test(r)) {
      if (!inLijst) {
        html.push('<ul>');
        inLijst = true;
      }
      html.push(`<li>${inlineMd(r.replace(/^\s*[-*]\s+/, ''))}</li>`);
    } else if (/^\s*\d+\.\s+/.test(r)) {
      if (!inLijst) {
        html.push('<ul>');
        inLijst = true;
      }
      html.push(`<li>${inlineMd(r.trim())}</li>`);
    } else if (r.trim() === '') {
      sluitLijst();
    } else {
      sluitLijst();
      html.push(`<p>${inlineMd(r)}</p>`);
    }
  }
  sluitLijst();
  if (inCode) html.push('</code></pre>');
  return html.join('\n');
}

const CRC_TABEL = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  CRC_TABEL[i] = c >>> 0;
}

function crc32(buf) {
  let crc = 0xffffffff;
  for (let i = 0; i < buf.length; i++) crc = CRC_TABEL[(crc ^ buf[i]) & 0xff] ^ (crc >>> 8);
  return (crc ^ 0xffffffff) >>> 0;
}

function maakZip(bestanden) {
  const lokaal = [];
  const centraal = [];
  let verschuiving = 0;

  for (const { naam, data } of bestanden) {
    const naamBuf = Buffer.from(naam, 'utf8');
    const comp = zlib.deflateRawSync(data, { level: 6 });
    const crc = crc32(data);

    const lh = Buffer.alloc(30);
    lh.writeUInt32LE(0x04034b50, 0);
    lh.writeUInt16LE(20, 4);
    lh.writeUInt16LE(0x0800, 6); // UTF-8
    lh.writeUInt16LE(8, 8); // deflate
    lh.writeUInt16LE(0, 10);
    lh.writeUInt16LE(0, 12);
    lh.writeUInt32LE(crc, 14);
    lh.writeUInt32LE(comp.length, 18);
    lh.writeUInt32LE(data.length, 22);
    lh.writeUInt16LE(naamBuf.length, 26);
    lh.writeUInt16LE(0, 28);
    lokaal.push(lh, naamBuf, comp);

    const ch = Buffer.alloc(46);
    ch.writeUInt32LE(0x02014b50, 0);
    ch.writeUInt16LE(20, 4);
    ch.writeUInt16LE(20, 6);
    ch.writeUInt16LE(0x0800, 8); // UTF-8
    ch.writeUInt16LE(8, 10); // deflate
    ch.writeUInt16LE(0, 12);
    ch.writeUInt16LE(0, 14);
    ch.writeUInt32LE(crc, 16);
    ch.writeUInt32LE(comp.length, 20);
    ch.writeUInt32LE(data.length, 24);
    ch.writeUInt16LE(naamBuf.length, 28);
    ch.writeUInt16LE(0, 30);
    ch.writeUInt16LE(0, 32);
    ch.writeUInt16LE(0, 34);
    ch.writeUInt16LE(0, 36);
    ch.writeUInt32LE(0, 38);
    ch.writeUInt32LE(verschuiving, 42);
    centraal.push(ch, naamBuf);

    verschuiving += lh.length + naamBuf.length + comp.length;
  }

  const cdBuf = Buffer.concat(centraal);
  const eind = Buffer.alloc(22);
  eind.writeUInt32LE(0x06054b50, 0);
  eind.writeUInt16LE(0, 4);
  eind.writeUInt16LE(0, 6);
  eind.writeUInt16LE(bestanden.length, 8);
  eind.writeUInt16LE(bestanden.length, 10);
  eind.writeUInt32LE(cdBuf.length, 12);
  eind.writeUInt32LE(verschuiving, 16);
  eind.writeUInt16LE(0, 20);

  return Buffer.concat([...lokaal, cdBuf, eind]);
}

function formatGrootte(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1).replace('.', ',')} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2).replace('.', ',')} MB`;
}

function downloadsHtml() {
  const rijen = (groep) =>
    DOWNLOADS.filter((d) => d.groep === groep)
      .map((d) => {
        let grootte = '—';
        try {
          grootte = formatGrootte(fs.statSync(path.join(root, d.pad)).size);
        } catch {
          grootte = 'niet gevonden';
        }
        const statusKlasse = d.status === 'Nieuw' ? 'badge nieuw' : 'badge';
        const bestandsnaam = path.basename(d.pad);
        return `<div class="dl-rij">
          <div class="dl-info">
            <div class="dl-pad"><code>${ontsnap(d.pad)}</code> <span class="${statusKlasse}">${ontsnap(d.status)}</span></div>
            <div class="dl-uitleg">${ontsnap(d.uitleg)} · ${ontsnap(grootte)}</div>
          </div>
          <div class="dl-knoppen">
            <button type="button" class="dl-kopie" data-pad="${ontsnap(d.pad)}">Kopieer</button>
            <a class="dl-knop" href="/download?pad=${encodeURIComponent(d.pad)}" download="${ontsnap(bestandsnaam)}">Download</a>
          </div>
        </div>`;
      })
      .join('\n');

  return `
    <h1>Bestanden downloaden (app 2.7 / server UITGAVE 56)</h1>
    <p>Download hieronder alle gewijzigde en nieuwe bestanden om ze rechtstreeks in GitHub op <code>main</code> te zetten. Lukt een download niet in dit deelvenster, gebruik dan <strong>Kopieer</strong> of open de knop in een nieuw browsertabblad.</p>
    <div class="dl-acties">
      <a class="dl-hoofd" href="/download-alles.zip?groep=code" download="lara-documenten-uitgave56-code.zip">Download alle 8 codebestanden (.zip)</a>
      <a class="dl-secundair" href="/download-alles.zip?groep=alles" download="lara-documenten-uitgave56-compleet.zip">Download incl. documentatie (10 bestanden, .zip)</a>
    </div>
    <h2>Codebestanden (nodig voor de update)</h2>
    <div class="dl-lijst">${rijen('code')}</div>
    <h2>Documentatie (optioneel)</h2>
    <div class="dl-lijst">${rijen('docs')}</div>
    <h2>Na het uploaden naar GitHub</h2>
    <ul>
      <li>Voer eenmalig in Termux op de OnePlus 10 Pro uit: <code>pkg install poppler</code> (voor PDF-bestanden).</li>
      <li>Controleer op GitHub onder <strong>Actions → Basiscontrole</strong> of alles groen is.</li>
      <li>Voer <strong>Actions → Uitgave publiceren → Run workflow</strong> uit met <code>doel: beide</code>.</li>
    </ul>
    <script>
      document.querySelectorAll('.dl-kopie').forEach(function (knop) {
        knop.addEventListener('click', async function () {
          const pad = knop.getAttribute('data-pad');
          const oud = knop.textContent;
          knop.textContent = 'Laden…';
          try {
            const res = await fetch('/raw?pad=' + encodeURIComponent(pad));
            if (!res.ok) throw new Error('status');
            const tekst = await res.text();
            await navigator.clipboard.writeText(tekst);
            knop.textContent = 'Gekopieerd!';
          } catch {
            knop.textContent = 'Mislukt';
          }
          setTimeout(function () { knop.textContent = oud; }, 1800);
        });
      });
    </script>
  `;
}

function pagina(actiefDoc, tab) {
  const isDownloads = tab === 'downloads';
  const doc = DOCS.includes(actiefDoc) ? actiefDoc : 'HANDOFF.md';
  const v = leesVersies();
  const inhoud = isDownloads ? '' : leesTekst(doc);
  const nav = [
    `<a href="/" class="dl-tab">Hologram Lookbook</a>`,
    `<a href="/?tab=downloads" class="${isDownloads ? 'actief' : 'dl-tab'}">Downloads</a>`,
    ...DOCS.map(
      (d) =>
        `<a href="/?doc=${encodeURIComponent(d)}" class="${!isDownloads && d === doc ? 'actief' : ''}">${ontsnap(d)}</a>`
    ),
  ].join('');
  const modellenLijst = v.modellen
    .map(
      (m) =>
        `<li><code>${ontsnap(m.id)}</code> — ${ontsnap(m.naam)}${m.grootte ? ` (${ontsnap(m.grootte)})` : ''}</li>`
    )
    .join('');

  return `<!DOCTYPE html>
<html lang="nl">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>lara-assistent · Samenwerkingsoverzicht</title>
  <meta name="description" content="Alleen-lezen samenwerkingsoverzicht voor de Android-app en lokale Python-server van lara-assistent.">
  <style>
    :root { --primair: #17695A; --diep: #07130F; --licht: #F4F7F6; --kaart: #FFFFFF; --rand: #DCE5E2; --tekst: #14221E; --zacht: #4E635D; }
    * { box-sizing: border-box; }
    body { margin: 0; font: 15px/1.55 system-ui, -apple-system, Roboto, sans-serif; color: var(--tekst); background: var(--licht); }
    header { background: var(--diep); color: #fff; padding: 18px 24px; border-bottom: 3px solid var(--primair); }
    header h1 { margin: 0; font-size: 20px; font-weight: 650; }
    header p { margin: 4px 0 0; font-size: 13px; color: #B7D4CC; }
    .meta { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 14px; }
    .kaart-meta { background: rgba(255,255,255,0.08); border: 1px solid rgba(111,203,182,0.28); border-radius: 6px; padding: 6px 12px; font-size: 13px; }
    main { max-width: 980px; margin: 22px auto; padding: 0 18px 40px; }
    nav { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 16px; }
    nav a { text-decoration: none; color: var(--primair); background: var(--kaart); border: 1px solid var(--rand); padding: 8px 14px; border-radius: 6px; font-weight: 600; font-size: 14px; }
    nav a.dl-tab { border-color: var(--primair); }
    nav a.actief { background: var(--primair); color: #fff; border-color: var(--primair); }
    article { background: var(--kaart); border: 1px solid var(--rand); border-radius: 8px; padding: 24px 28px; }
    article h1 { margin-top: 0; font-size: 22px; color: var(--diep); }
    article h2 { margin-top: 22px; font-size: 17px; color: var(--primair); border-bottom: 1px solid var(--rand); padding-bottom: 4px; }
    article h3 { margin-top: 16px; font-size: 15px; }
    article code { background: #EDF3F1; padding: 1px 5px; border-radius: 4px; font-size: 13.5px; word-break: break-all; }
    article pre { background: var(--diep); color: #E4F2EE; padding: 14px; border-radius: 6px; overflow-x: auto; font-size: 13px; line-height: 1.45; }
    article pre code { background: transparent; padding: 0; color: inherit; word-break: normal; }
    article ul { padding-left: 20px; }
    article li { margin: 4px 0; }
    article hr { border: none; border-top: 1px solid var(--rand); margin: 18px 0; }
    .dl-acties { display: flex; flex-wrap: wrap; gap: 10px; margin: 18px 0 22px; }
    .dl-hoofd, .dl-secundair, .dl-knop { display: inline-block; text-decoration: none; font-weight: 600; border-radius: 6px; transition: opacity 0.15s; }
    .dl-hoofd:hover, .dl-secundair:hover, .dl-knop:hover { opacity: 0.88; }
    .dl-hoofd { background: var(--primair); color: #fff; padding: 10px 18px; font-size: 14px; }
    .dl-secundair { background: #EDF3F1; color: var(--diep); border: 1px solid var(--rand); padding: 10px 16px; font-size: 14px; }
    .dl-lijst { display: flex; flex-direction: column; gap: 8px; }
    .dl-rij { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 12px 14px; border: 1px solid var(--rand); border-radius: 6px; background: #FAFCFB; flex-wrap: wrap; }
    .dl-info { min-width: 240px; flex: 1; }
    .dl-pad { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
    .dl-uitleg { margin-top: 3px; font-size: 13px; color: var(--zacht); }
    .dl-knoppen { display: flex; gap: 8px; align-items: center; }
    .dl-kopie { background: #EDF3F1; color: var(--diep); border: 1px solid var(--rand); padding: 7px 12px; font: 600 13px/1.2 system-ui, -apple-system, Roboto, sans-serif; border-radius: 6px; cursor: pointer; white-space: nowrap; }
    .dl-kopie:hover { background: #E1ECE8; }
    .dl-knop { background: var(--diep); color: #fff; padding: 7px 14px; font-size: 13px; white-space: nowrap; }
    .badge { font-size: 11px; font-weight: 650; text-transform: uppercase; letter-spacing: 0.03em; padding: 2px 7px; border-radius: 4px; background: #E3EFEA; color: var(--primair); }
    .badge.nieuw { background: #17695A; color: #fff; }
    footer { margin-top: 16px; background: var(--kaart); border: 1px solid var(--rand); border-radius: 8px; padding: 14px 20px; font-size: 13px; color: var(--zacht); }
    footer ul { margin: 6px 0 0; padding-left: 18px; }
  </style>
</head>
<body>
  <header>
    <h1>lara-assistent · Samenwerkingsoverzicht</h1>
    <p>Alleen-lezen AI Studio preview uit <code>preview/</code> — de echte Android-app en Python-server blijven onaangetast.</p>
    <div class="meta">
      <div class="kaart-meta">App: <strong>${ontsnap(v.appNaam)}</strong> (code ${ontsnap(v.appCode)})</div>
      <div class="kaart-meta">Server: <strong>UITGAVE ${ontsnap(v.serverUitgave)}</strong></div>
      <div class="kaart-meta">Actief model: <strong>${ontsnap(v.actiefModel)}</strong></div>
      <div class="kaart-meta">Doelhardware: <strong>OnePlus 10 Pro (12 GB RAM)</strong></div>
    </div>
  </header>
  <main>
    <nav>${nav}</nav>
    <article>${isDownloads ? downloadsHtml() : inhoud ? renderMd(inhoud) : `<p>Bestand <code>${ontsnap(doc)}</code> niet gevonden.</p>`}</article>
    <footer>
      <strong>Bekende lokale modellen in <code>server/assistent.py</code>:</strong>
      <ul>${modellenLijst || '<li>Geen modellen gevonden.</li>'}</ul>
    </footer>
  </main>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  const url = new URL(req.url || '/', `http://${req.headers.host || 'localhost'}`);
  if (url.pathname === '/favicon.ico') {
    res.writeHead(204);
    res.end();
    return;
  }
  if (url.pathname === '/raw') {
    const pad = url.searchParams.get('pad') || '';
    const item = DOWNLOAD_MAP.get(pad);
    if (!item) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Bestand niet in downloadlijst.');
      return;
    }
    try {
      const data = fs.readFileSync(path.join(root, item.pad));
      res.writeHead(200, {
        'Content-Type': 'text/plain; charset=utf-8',
        'Content-Length': String(data.length),
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
      });
      res.end(data);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Bestand kon niet gelezen worden.');
    }
    return;
  }
  if (url.pathname === '/download') {
    const pad = url.searchParams.get('pad') || '';
    const item = DOWNLOAD_MAP.get(pad);
    if (!item) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Bestand niet in downloadlijst.');
      return;
    }
    const volledig = path.join(root, item.pad);
    try {
      const data = fs.readFileSync(volledig);
      const naam = path.basename(item.pad);
      res.writeHead(200, {
        'Content-Type': 'application/octet-stream',
        'Content-Disposition': `attachment; filename="${naam}"`,
        'Content-Length': String(data.length),
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
      });
      res.end(data);
    } catch {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Bestand kon niet gelezen worden.');
    }
    return;
  }
  if (url.pathname === '/download-alles.zip') {
    const groep = url.searchParams.get('groep') === 'alles' ? 'alles' : 'code';
    const lijst = DOWNLOADS.filter((d) => groep === 'alles' || d.groep === 'code');
    try {
      const bestanden = lijst.map((d) => ({
        naam: d.pad,
        data: fs.readFileSync(path.join(root, d.pad)),
      }));
      const zip = maakZip(bestanden);
      const bestandsnaam = groep === 'alles' ? 'lara-documenten-uitgave56-compleet.zip' : 'lara-documenten-uitgave56-code.zip';
      res.writeHead(200, {
        'Content-Type': 'application/zip',
        'Content-Disposition': `attachment; filename="${bestandsnaam}"`,
        'Content-Length': String(zip.length),
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
      });
      res.end(zip);
    } catch {
      res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('ZIP maken mislukte.');
    }
    return;
  }
  if (url.pathname.startsWith('/hologram-assets/')) {
    const naam = url.pathname.slice('/hologram-assets/'.length);
    if (!HOLO_WEBP_PATROON.test(naam)) {
      res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Ongeldige bestandsnaam.');
      return;
    }
    const uitbreidingPad = path.resolve(HOLO_UITBREIDING_DIR, naam);
    if (uitbreidingPad.startsWith(HOLO_UITBREIDING_DIR + path.sep) && fs.existsSync(uitbreidingPad)) {
      stuurBestand(res, uitbreidingPad, 'image/webp', 'no-store');
      return;
    }
    const volledig = path.resolve(HOLO_NIEUW_DIR, naam);
    if (!volledig.startsWith(HOLO_NIEUW_DIR + path.sep)) {
      res.writeHead(403, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Verboden pad.');
      return;
    }
    stuurBestand(res, volledig, 'image/webp', 'no-store');
    return;
  }
  if (url.pathname.startsWith('/bestaand-hologram/')) {
    const naam = url.pathname.slice('/bestaand-hologram/'.length);
    if (!HOLO_BESTAAND_TOEGESTAAN.has(naam)) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Bestand niet gevonden.');
      return;
    }
    stuurBestand(res, path.join(HOLO_APP_DIR, naam), 'image/webp');
    return;
  }
  if (url.pathname.startsWith('/hologram-js/')) {
    const naam = url.pathname.slice('/hologram-js/'.length);
    if (!HOLO_JS_TOEGESTAAN.has(naam)) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Script niet gevonden.');
      return;
    }
    stuurBestand(res, path.join(HOLO_APP_DIR, naam), 'application/javascript; charset=utf-8');
    return;
  }
  if (url.pathname === '/holo-plaat.mjs') {
    stuurBestand(res, path.join(hier, 'holo-plaat.mjs'), 'application/javascript; charset=utf-8', 'no-store');
    return;
  }
  if (url.pathname === '/hologram' || (url.pathname === '/' && !url.searchParams.has('tab') && !url.searchParams.has('doc'))) {
    stuurBestand(res, path.join(hier, 'hologram.html'), 'text/html; charset=utf-8', 'no-store');
    return;
  }
  if (url.pathname === '/api/overzicht') {
    const body = JSON.stringify({ ...leesVersies(), docs: DOCS, downloads: DOWNLOADS });
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
    res.end(body);
    return;
  }
  const tab = url.searchParams.get('tab') || (url.searchParams.has('doc') ? 'docs' : 'downloads');
  const html = pagina(url.searchParams.get('doc') || 'HANDOFF.md', tab);
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(html);
});

server.listen(POORT, HOST, () => {
  console.log(`[preview] Samenwerkingsoverzicht actief op http://${HOST}:${POORT}`);
});
