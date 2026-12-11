'use strict';
const fs = require('fs');

for (const file of process.argv.slice(2)) {
  const buf = fs.readFileSync(file);
  const s = buf.toString('latin1');
  let problems = [];

  const xrefPos = parseInt(s.match(/startxref\n(\d+)/)[1], 10);
  if (s.slice(xrefPos, xrefPos + 4) !== 'xref') problems.push('bad startxref');
  const xrefBody = s.slice(xrefPos);
  const entries = [...xrefBody.matchAll(/^(\d{10}) 00000 n /gm)];
  entries.forEach((m, i) => {
    const off = parseInt(m[1], 10);
    const head = s.slice(off, off + 12);
    if (!new RegExp('^' + (i + 1) + ' 0 obj').test(head)) problems.push(`xref ${i + 1} -> "${head}"`);
  });

  const lens = [...s.matchAll(/<< \/Length (\d+) >>\nstream\n/g)];
  for (const m of lens) {
    const start = m.index + m[0].length;
    const end = s.indexOf('\nendstream', start);
    if (end - start !== parseInt(m[1], 10)) problems.push(`stream length mismatch at ${m.index}: declared ${m[1]} actual ${end - start}`);
  }

  const streams = [...s.matchAll(/stream\n([\s\S]*?)\nendstream/g)].map(m => m[1]);
  streams.forEach((st, pi) => {
    for (const t of st.matchAll(/1 0 0 1 ([\d.]+) ([\d.-]+) Tm \((.*?)\) Tj/g)) {
      const x = parseFloat(t[1]), y = parseFloat(t[2]);
      if (x < 20) problems.push(`p${pi + 1} text x=${x} "${t[3].slice(0, 30)}"`);
      if (y < 28 || y > 815) problems.push(`p${pi + 1} text y=${y} "${t[3].slice(0, 30)}"`);
    }
    for (const r of st.matchAll(/([\d.]+) ([\d.-]+) ([\d.]+) ([\d.]+) re/g)) {
      const x = parseFloat(r[1]), y = parseFloat(r[2]), w = parseFloat(r[3]), h = parseFloat(r[4]);
      if (x + w > 595.3 || y < 25 || y + h > 820) problems.push(`p${pi + 1} rect ${r[0]}`);
      if (h < 0 || w < 0) problems.push(`p${pi + 1} negative rect ${r[0]}`);
    }
  });

  console.log(file.split('/').pop(), '->', streams.length, 'pages,', problems.length, 'problems');
  problems.slice(0, 20).forEach(p => console.log('  !', p));
}
