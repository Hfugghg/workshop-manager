import { readFileSync, writeFileSync } from 'node:fs';

const { assets } = JSON.parse(readFileSync(0, 'utf8'));
let readme = readFileSync('README.md', 'utf8');
for (const suffix of ['.apk', '-setup.exe', '-windows-x64-portable.zip']) {
  const matches = assets.filter(({ name }) =>
    /^WorkshopManager-[\w.+-]+$/.test(name) && name.endsWith(suffix)
  );
  if (matches.length !== 1) throw new Error(`Expected one release asset for ${suffix}`);
  const { name, browser_download_url } = matches[0];
  const links = [...readme.matchAll(/^\| [^|]+ \| (\[(WorkshopManager-[\w.+-]+)\]\(https:\/\/github\.com\/[^)]+\)) \|/gm)]
    .filter(([, , filename]) => filename.endsWith(suffix));
  if (links.length !== 1) throw new Error(`Expected one README link for ${suffix}`);
  readme = readme.replace(links[0][1], () => `[${name}](${browser_download_url})`);
}
writeFileSync('README.md', readme);
