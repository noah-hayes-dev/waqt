#!/usr/bin/env node
/**
 * Put the engine inside index.html.
 *
 * index.html is the page and the engine in one file, so the browser build has
 * to be the same code as waqt.mjs. This copies waqt.mjs into the page's
 * <script type="module"> block, dropping the ESM exports, and leaves the page
 * code that follows alone.
 *
 *   node tools/sync-page.mjs        # rewrite index.html in place
 *   node tools/sync-page.mjs --check  # exit 1 if index.html is out of date
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const mjsPath = join(root, 'waqt.mjs');
const htmlPath = join(root, 'index.html');

const START = '<script type="module">';
const PAGE_MARK = 'const input = document.getElementById(';

function engineForPage(source) {
  return source
    .replace(/^export (const|function) /gm, '$1 ')
    .replace(/^export default .*$/gm, '')
    .replace(/\n{3,}/g, '\n\n')
    .trimEnd();
}

const engine = engineForPage(readFileSync(mjsPath, 'utf8'));
const html = readFileSync(htmlPath, 'utf8');

const open = html.indexOf(START);
const pageAt = html.indexOf(PAGE_MARK, open);
if (open === -1 || pageAt === -1) {
  console.error('sync-page: could not find the script block or the page code in index.html');
  process.exit(2);
}
const head = html.slice(0, open + START.length);
const tail = html.slice(pageAt);
const next = head + '\n' + engine + '\n\n' + tail;

if (process.argv.includes('--check')) {
  if (next !== html) { console.error('sync-page: index.html is out of date with waqt.mjs'); process.exit(1); }
  console.log('sync-page: index.html matches waqt.mjs');
  process.exit(0);
}
writeFileSync(htmlPath, next);
console.log('sync-page: index.html updated (' + engine.split('\n').length + ' engine lines)');
