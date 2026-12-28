#!/usr/bin/env node
// Lists the source strings passed to t(...) and Chinese literals not wrapped in t(...), so
// translators and reviewers have a worklist. Reports go to build/i18n/ (gitignored).
// Run: node scripts/i18n-extract.mjs
import { writeFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { scanSource } from './i18n-scan.mjs';

const repo = process.cwd();
const { keys, perFile, unwrapped } = scanSource(repo);

const outDir = join(repo, 'build', 'i18n');
mkdirSync(outDir, { recursive: true });
writeFileSync(join(outDir, 'keys.txt'), keys.join('\n') + '\n');
writeFileSync(join(outDir, 'keys.json'), JSON.stringify(keys, null, 2) + '\n');
writeFileSync(join(outDir, 'unwrapped.txt'), unwrapped.join('\n') + '\n');
writeFileSync(join(outDir, 'per-file.txt'), perFile.join('\n') + '\n');

console.log(`keys: ${keys.length}`);
console.log(`files with t(): ${perFile.length}`);
console.log(`lines with Chinese literals not mentioning t(): ${unwrapped.length}`);
console.log('written: build/i18n/{keys.txt,keys.json,unwrapped.txt,per-file.txt}');
