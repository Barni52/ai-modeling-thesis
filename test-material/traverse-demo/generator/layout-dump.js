'use strict';
const fs = require('fs');
const { textWidth } = require('./pdf-engine.js');

const file = process.argv[2];
const s = fs.readFileSync(file).toString('latin1');
const streams = [...s.matchAll(/stream\n([\s\S]*?)\nendstream/g)].map(m => m[1]);
let overflow = 0;
streams.forEach((st, pi) => {
  const texts = [];
  for (const t of st.matchAll(/\/(F\d) ([\d.]+) Tf 1 0 0 1 ([\d.]+) ([\d.-]+) Tm \((.*?)\) Tj/g)) {
    const size = parseFloat(t[2]), x = parseFloat(t[3]), y = parseFloat(t[4]);
    const str = t[5].replace(/\\([()\\])/g, '$1');
    const w = textWidth(str, size, t[1] === 'F2');
    if (x + w > 595.28 - 40 && !/^\.( \.)*/.test(str)) {
      overflow++;
      console.log(`OVERFLOW p${pi + 1} x=${x.toFixed(0)} w=${w.toFixed(0)} "${str.slice(0, 60)}"`);
    }
    texts.push({ x, y, str, size });
  }
  if (process.argv[3] === 'dump') {
    console.log(`\n===== PAGE ${pi + 1} =====`);
    texts.sort((a, b) => b.y - a.y || a.x - b.x);
    let lastY = null, line = '';
    for (const t of texts) {
      if (lastY !== null && Math.abs(t.y - lastY) > 2) { console.log(line); line = ''; }
      line += (line ? ' | ' : '') + t.str;
      lastY = t.y;
    }
    if (line) console.log(line);
  }
});
console.log('\ntotal right-overflows:', overflow);
