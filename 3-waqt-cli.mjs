#!/usr/bin/env node
/**
 * waqt CLI — resolve Arabic dialect time and numbers into tool-call arguments.
 *
 *   waqt "فكرني بكرة الساعة ٧ ونص"
 *   waqt --json --tz Africa/Cairo --now 2026-12-05T16:40:00 "بعد ٣ أيام"
 *   echo "الاجتماع يوم التلات الساعة ١٠ الصبح" | waqt --json
 */
import { parse, VERSION } from './waqt.mjs';

function usage() {
  return `waqt ${VERSION} — Arabic (dialect-first) time and number resolver

usage:
  waqt [options] <text ...>
  echo "<text>" | waqt [options]

options:
  --tz <IANA zone>     timezone to resolve against (default Africa/Cairo)
  --now <ISO time>     reference time (default: the current time)
  --json               machine-readable output
  --quiet              print only resolved ISO timestamps, one per line
  -h, --help           this help

examples:
  waqt "فكرني بكرة الساعة ٧ ونص"
  waqt --json "الاجتماع يوم التلات الساعة ١٠ الصبح"
  waqt --now 2026-12-05T16:40:00 "بعد ساعتين"
`;
}

function main(argv) {
  const args = argv.slice(2);
  const opts = { timezone: 'Africa/Cairo', now: undefined, json: false, quiet: false };
  const words = [];
  for (let i = 0; i < args.length; i++) {
    const a = args[i];
    if (a === '-h' || a === '--help') { process.stdout.write(usage()); return 0; }
    else if (a === '--json') opts.json = true;
    else if (a === '--quiet') opts.quiet = true;
    else if (a === '--tz') { opts.timezone = args[++i]; }
    else if (a === '--now') { opts.now = args[++i]; }
    else if (a.startsWith('--tz=')) { opts.timezone = a.slice(5); }
    else if (a.startsWith('--now=')) { opts.now = a.slice(6); }
    else if (a.startsWith('-')) { process.stderr.write('unknown option: ' + a + '\n\n' + usage()); return 2; }
    else words.push(a);
  }

  const run = (text) => {
    const out = parse(text, { timezone: opts.timezone, now: opts.now });
    if (opts.json) {
      process.stdout.write(JSON.stringify(out, null, 2) + '\n');
      return;
    }
    if (opts.quiet) {
      for (const m of out.matches) {
        const r = m.resolved || {};
        if (r.iso) process.stdout.write(r.iso + '\n');
        else if (r.date) process.stdout.write(r.date + '\n');
      }
      return;
    }
    process.stdout.write(`input      ${out.input}\n`);
    process.stdout.write(`reference  ${out.reference.iso}  (${out.reference.timezone})\n`);
    if (!out.matches.length) {
      process.stdout.write('matches    none — nothing in this text resolved to a time, date, duration or amount\n');
      return;
    }
    for (const m of out.matches) {
      const r = m.resolved || {};
      const value = r.iso || r.date || (r.minutes !== undefined ? r.human : '') || (r.frequency ? r.frequency : '') || (r.value !== undefined ? `${r.value} ${r.currency}` : '');
      process.stdout.write(`\nmatch      ${m.surface}\n`);
      process.stdout.write(`kind       ${m.kind}\n`);
      process.stdout.write(`resolved   ${value}\n`);
      if (r.human && r.iso) process.stdout.write(`human      ${r.human}\n`);
      process.stdout.write(`confidence ${m.confidence}\n`);
      if (m.assumptions.length) {
        for (const a of m.assumptions) process.stdout.write(`assumed    ${a}\n`);
      }
    }
  };

  if (words.length) {
    run(words.join(' '));
    return 0;
  }

  let data = '';
  process.stdin.setEncoding('utf8');
  process.stdin.on('data', (c) => { data += c; });
  process.stdin.on('end', () => {
    const text = data.trim();
    if (!text) { process.stdout.write(usage()); process.exit(1); }
    run(text);
  });
  return null;
}

const code = main(process.argv);
if (code !== null) process.exit(code);
