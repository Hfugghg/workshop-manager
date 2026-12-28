// Shared source scan for the i18n scripts: every literal key passed to t("…") and every
// Chinese string literal on a line that never mentions t(…), for manual follow-up.
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

export const ROOTS = [
  'android-app/core/src/jvmShared',
  'android-app/core/src/desktopMain',
  'android-app/app/src/main',
  'desktop-app/src/main',
];

function* walk(dir) {
  for (const name of readdirSync(dir)) {
    const full = join(dir, name);
    if (statSync(full).isDirectory()) {
      if (name === 'build' || name === '.gradle' || name.startsWith('.')) continue;
      yield* walk(full);
    } else if (name.endsWith('.kt')) {
      yield full;
    }
  }
}

function decodeKotlin(s) {
  return s.replace(/\\(.)/g, (_, c) => {
    switch (c) {
      case 'n': return '\n';
      case 't': return '\t';
      case 'r': return '\r';
      case '"': return '"';
      case "'": return "'";
      case '\\': return '\\';
      case '$': return '$';
      default: return '\\' + c;
    }
  });
}

export function scanSource(repo) {
  const call = /\bt\(\s*"((?:[^"\\\n]|\\.)*)"\s*[,)]/g;
  const keys = new Set();
  const perFile = [];
  const unwrapped = [];

  for (const root of ROOTS) {
    for (const file of walk(join(repo, root))) {
      const text = readFileSync(file, 'utf8');
      const rel = relative(repo, file).replaceAll('\\', '/');
      let count = 0;
      for (const m of text.matchAll(call)) {
        const key = decodeKotlin(m[1]);
        if (key.length === 0) continue;
        keys.add(key);
        count++;
      }
      if (count) perFile.push(`${count}\t${rel}`);
      text.split('\n').forEach((line, i) => {
        const trimmed = line.trimStart();
        if (trimmed.startsWith('//') || trimmed.startsWith('*') || trimmed.startsWith('/*')) return;
        if (!/[\u4e00-\u9fff]/.test(line)) return;
        const literals = line.match(/"(?:[^"\\]|\\.)*"/g);
        if (!literals) return;
        if (/\bt\(/.test(line)) return;
        const chinese = literals.filter((l) => /[\u4e00-\u9fff]/.test(l));
        if (chinese.length) unwrapped.push(`${rel}:${i + 1}\t${chinese.join(' | ')}`);
      });
    }
  }

  return {
    keys: [...keys].sort((a, b) => a.localeCompare(b, 'zh')),
    perFile,
    unwrapped,
  };
}
