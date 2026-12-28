#!/usr/bin/env node
// Generates the Chinese release notes for GitHub Releases from commit subjects.
// Commits between the previous v* tag and --tag are grouped by Conventional Commits prefix
// (feat:, fix:, perf:, or a "!" breaking-change marker); anything else goes under 其他.
// Run: node scripts/release-notes.mjs --tag v0.2.0 [--previous v0.1.0] [--repo owner/name] [--output file]
import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';

const USAGE =
  'Usage: node scripts/release-notes.mjs --tag <tag> [--previous <tag>] [--repo <owner/name>] [--output <file>]';

const OPTIONS = new Set(['tag', 'previous', 'repo', 'output']);

const SECTIONS = [
  ['breaking', '破坏性变更'],
  ['feat', '新功能'],
  ['fix', '问题修复'],
  ['perf', '性能优化'],
  ['other', '其他'],
];

const TYPE_ALIASES = {
  feat: 'feat',
  feature: 'feat',
  fix: 'fix',
  bugfix: 'fix',
  hotfix: 'fix',
  perf: 'perf',
};

const CONVENTIONAL_SUBJECT = /^([A-Za-z]+)(?:\(([^()]*)\))?(!)?[:：]\s*(.+)$/;

function fail(message) {
  console.error(`release-notes: ${message}`);
  process.exit(1);
}

function parseArgs(argv) {
  const options = {};
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg === '--help' || arg === '-h') {
      console.log(USAGE);
      process.exit(0);
    }
    if (!arg.startsWith('--')) fail(`unexpected argument: ${arg}\n${USAGE}`);
    const name = arg.slice(2);
    if (!OPTIONS.has(name)) fail(`unknown option: ${arg}\n${USAGE}`);
    const value = argv[++i];
    if (value === undefined || value.startsWith('--')) fail(`missing value for ${arg}`);
    options[name] = value;
  }
  return options;
}

function git(args, { allowFailure = false } = {}) {
  try {
    return execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
  } catch (error) {
    if (allowFailure) return null;
    const detail = String(error.stderr || '').trim() || error.message;
    fail(`git ${args.join(' ')} failed: ${detail}`);
  }
}

function verifyTag(tag) {
  const commit = git(['rev-parse', '--verify', '--quiet', `refs/tags/${tag}^{commit}`], {
    allowFailure: true,
  });
  if (!commit) fail(`tag ${tag} not found (fetch tags first: git fetch --tags)`);
}

function findPreviousTag(tag) {
  const result = git(['describe', '--tags', '--abbrev=0', '--match', 'v*', `${tag}^`], {
    allowFailure: true,
  });
  const previous = result ? result.trim() : '';
  return previous || null;
}

function inferRepo() {
  const remote = (git(['remote', 'get-url', 'origin'], { allowFailure: true }) || '').trim();
  const match = remote.match(/github\.com[:/]([^/]+\/[^/]+?)(?:\.git)?$/i);
  if (!match) {
    fail('cannot determine the GitHub repository; pass --repo owner/name or set GITHUB_REPOSITORY');
  }
  return match[1];
}

function parseCommit(subject) {
  const normalized = subject.replace(/\s+/g, ' ').trim();
  const match = normalized.match(CONVENTIONAL_SUBJECT);
  if (!match) {
    return { section: 'other', text: normalized };
  }
  const [, rawType, , breaking, description] = match;
  const type = TYPE_ALIASES[rawType.toLowerCase()] || 'other';
  return {
    section: breaking ? 'breaking' : type,
    text: description.trim(),
  };
}

function collectCommits(range) {
  const output = git([
    '-c',
    'i18n.logOutputEncoding=UTF-8',
    'log',
    '--no-merges',
    '--encoding=UTF-8',
    '--format=%h%x1f%s',
    range,
  ]);
  return output
    .split(/\r?\n/)
    .filter((line) => line.length > 0)
    .map((line) => {
      const separator = line.indexOf('\x1f');
      return parseCommit(separator < 0 ? line : line.slice(separator + 1));
    })
    .filter((commit) => commit.text.length > 0);
}

function buildNotes({ tag, previous, repo, commits }) {
  const groups = new Map(SECTIONS.map(([key]) => [key, []]));
  for (const commit of commits) {
    groups.get(commit.section).push(commit.text);
  }
  const blocks = [];
  for (const [key, title] of SECTIONS) {
    const items = groups.get(key);
    if (items.length === 0) continue;
    blocks.push(`## ${title}\n\n${items.map((item) => `- ${item}`).join('\n')}`);
  }
  const rangeLabel = previous ? `${previous}...${tag}` : tag;
  const linkPath = previous
    ? `compare/${previous}...${tag}`
    : `commits/${tag}`;
  blocks.push(`**完整变更**：[${rangeLabel}](https://github.com/${repo}/${linkPath})`);
  return `${blocks.join('\n\n')}\n`;
}

const options = parseArgs(process.argv.slice(2));
const tag = options.tag;
if (!tag) fail(`--tag is required\n${USAGE}`);

verifyTag(tag);
let previous = options.previous || null;
if (previous) {
  verifyTag(previous);
} else {
  previous = findPreviousTag(tag);
}

const repo = options.repo || process.env.GITHUB_REPOSITORY || inferRepo();
if (!/^[\w.-]+\/[\w.-]+$/.test(repo)) fail(`invalid repository: ${repo}`);

const range = previous ? `${previous}..${tag}` : tag;
const commits = collectCommits(range);
if (commits.length === 0) {
  fail(`no non-merge commits found in range ${previous ? range : tag}`);
}

const notes = buildNotes({ tag, previous, repo, commits });
if (options.output) {
  writeFileSync(options.output, notes, 'utf8');
} else {
  process.stdout.write(notes);
}
