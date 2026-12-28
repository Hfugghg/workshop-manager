#!/usr/bin/env node
// Validates the translation tables in resources/i18n. The tables are the single source of truth
// (keys are sorted/copied from en.json); this script checks them against en.json and the source.
// Run: node scripts/i18n-check.mjs
import { readFileSync, existsSync } from 'node:fs';
import { join } from 'node:path';
import { scanSource } from './i18n-scan.mjs';

const repo = process.cwd();
const outDir = join(repo, 'android-app', 'core', 'src', 'jvmShared', 'resources', 'i18n');
const langs = ['en', 'zh-Hant', 'ja', 'ko', 'ru', 'es', 'pt-BR', 'fr', 'de', 'it', 'pl', 'tr'];
const reference = 'en';

function placeholders(text) {
  return [...text.matchAll(/\{(\d+)\}/g)].map((m) => m[1]).sort().join(',');
}

let failed = false;

function load(lang) {
  const file = join(outDir, `${lang}.json`);
  if (!existsSync(file)) {
    console.log(`${lang}: MISSING FILE ${file}`);
    failed = true;
    return null;
  }
  try {
    return JSON.parse(readFileSync(file, 'utf8'));
  } catch (e) {
    console.log(`${lang}: INVALID JSON (${e.message})`);
    failed = true;
    return null;
  }
}

const en = load(reference);
if (!en) process.exit(1);

// Keys passed to t("...") in the source that en.json does not have: they would stay Chinese.
const { keys: usedKeys } = scanSource(repo);
const untranslated = usedKeys.filter((k) => !(k in en));
if (untranslated.length) {
  console.log(`source keys missing from ${reference}.json: ${untranslated.length}`);
  for (const k of untranslated) console.log(`  ${k}`);
  failed = true;
}

for (const lang of langs) {
  const table = lang === reference ? en : load(lang);
  if (!table) continue;
  const keys = Object.keys(en);
  const missing = keys.filter((k) => !(k in table));
  const extra = Object.keys(table).filter((k) => !(k in en));
  const empty = Object.entries(table).filter(([, v]) => typeof v !== 'string' || v.trim() === '');
  const badPlaceholders = keys
    .filter((k) => k in table && placeholders(k) !== placeholders(table[k]))
    .map((k) => `${k} => ${table[k]}`);
  // zh-Hant and Japanese legitimately use Han characters, so they are left out of this check.
  const chineseLeft = Object.entries(table)
    .filter(([, v]) => lang !== 'zh-Hant' && lang !== 'ja' && /[\u4e00-\u9fff]/.test(v))
    .map(([k, v]) => `${k} => ${v}`);
  console.log(
    `${lang}: ${Object.keys(table).length}/${keys.length} keys, missing ${missing.length}, ` +
    `extra ${extra.length}, empty ${empty.length}, placeholder mismatches ${badPlaceholders.length}, ` +
    `chinese left ${chineseLeft.length}`,
  );
  for (const line of [...badPlaceholders, ...chineseLeft].slice(0, 3)) console.log(`  ${line}`);
  if (missing.length || extra.length || empty.length || badPlaceholders.length) failed = true;
}

console.log(failed ? 'RESULT: incomplete' : 'RESULT: complete');
process.exitCode = failed ? 1 : 0;
