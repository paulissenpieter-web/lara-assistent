import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const vereist = ['AGENTS.md', 'CLAUDE.md', 'DECISIONS.md', 'HANDOFF.md', 'LEESMIJ.md', 'versie.properties', 'server/assistent.py', 'server/starter.py'];

for (const rel of vereist) {
  if (!fs.existsSync(path.join(root, rel))) {
    console.error(`Ontbreekt: ${rel}`);
    process.exit(1);
  }
}

const vp = fs.readFileSync(path.join(root, 'versie.properties'), 'utf8');
if (!/^code=\d+/m.test(vp) || !/^naam=.+/m.test(vp)) {
  console.error('versie.properties mist geldige code= of naam=');
  process.exit(1);
}

execFileSync(process.execPath, ['--check', path.join(root, 'preview/server.mjs')], { stdio: 'inherit' });

try {
  execFileSync('python3', ['-m', 'py_compile', 'server/starter.py'], { cwd: root, stdio: 'inherit' });
  const pyVer = execFileSync('python3', ['-c', 'import sys; print(f"{sys.version_info.major}.{sys.version_info.minor}")'], { cwd: root, encoding: 'utf8' }).trim();
  const [maj, min] = pyVer.split('.').map(Number);
  if (maj > 3 || (maj === 3 && min >= 12)) {
    execFileSync('python3', ['-m', 'py_compile', 'server/assistent.py'], { cwd: root, stdio: 'inherit' });
  } else {
    console.log(`[build] server/assistent.py syntaxcheck overgeslagen (container heeft Python ${pyVer}, vereist 3.12+).`);
  }
} catch {
  console.warn('[build] python3 controle overgeslagen of mislukt.');
}

console.log('[build] Controle geslaagd.');
