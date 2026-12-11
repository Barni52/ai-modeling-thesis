'use strict';

const A4W = 595.28, A4H = 841.89;
const ML = 56.7, MR = 56.7, TOP = A4H - 64, BOTTOM = 66;
const CW = A4W - ML - MR;

const HELV = {' ':278,'!':278,'"':355,'#':556,'$':556,'%':889,'&':667,"'":191,'(':333,')':333,'*':389,'+':584,',':278,'-':333,'.':278,'/':278,'0':556,'1':556,'2':556,'3':556,'4':556,'5':556,'6':556,'7':556,'8':556,'9':556,':':278,';':278,'<':584,'=':584,'>':584,'?':556,'@':1015,'A':667,'B':667,'C':722,'D':722,'E':667,'F':611,'G':778,'H':722,'I':278,'J':500,'K':667,'L':556,'M':833,'N':722,'O':778,'P':667,'Q':778,'R':722,'S':667,'T':611,'U':722,'V':667,'W':944,'X':667,'Y':667,'Z':611,'[':278,'\\':278,']':278,'^':469,'_':556,'`':333,'a':556,'b':556,'c':500,'d':556,'e':556,'f':278,'g':556,'h':556,'i':222,'j':222,'k':500,'l':222,'m':833,'n':556,'o':556,'p':556,'q':556,'r':333,'s':500,'t':278,'u':556,'v':500,'w':722,'x':500,'y':500,'z':500,'{':334,'|':260,'}':334,'~':584};
const HELVB = {' ':278,'!':333,'"':474,'#':556,'$':556,'%':889,'&':722,"'":238,'(':333,')':333,'*':389,'+':584,',':278,'-':333,'.':278,'/':278,'0':556,'1':556,'2':556,'3':556,'4':556,'5':556,'6':556,'7':556,'8':556,'9':556,':':333,';':333,'<':584,'=':584,'>':584,'?':611,'@':975,'A':722,'B':722,'C':722,'D':722,'E':667,'F':611,'G':778,'H':722,'I':278,'J':556,'K':722,'L':611,'M':833,'N':722,'O':778,'P':667,'Q':778,'R':722,'S':667,'T':611,'U':722,'V':667,'W':944,'X':667,'Y':667,'Z':611,'[':333,'\\':278,']':333,'^':584,'_':556,'`':333,'a':556,'b':611,'c':556,'d':611,'e':556,'f':333,'g':611,'h':611,'i':278,'j':278,'k':556,'l':278,'m':889,'n':611,'o':611,'p':611,'q':611,'r':389,'s':556,'t':333,'u':611,'v':556,'w':778,'x':556,'y':556,'z':500,'{':389,'|':280,'}':389,'~':584};

const EXTRA = { '\u2022': 350, '\u00b0': 400, '\x95': 350, '\xb0': 400 };
function chW(map, ch) {
  if (EXTRA[ch] !== undefined) return EXTRA[ch];
  const w = map[ch];
  if (w !== undefined) return w;
  return 556;
}

function textWidth(str, size, bold) {
  const map = bold ? HELVB : HELV;
  let t = 0;
  for (const ch of str) t += chW(map, ch);
  return t * size / 1000;
}

function wrap(str, size, bold, maxW) {
  const words = String(str).split(' ');
  const lines = [];
  let cur = '';
  for (const w of words) {
    const cand = cur ? cur + ' ' + w : w;
    if (textWidth(cand, size, bold) <= maxW || !cur) cur = cand;
    else { lines.push(cur); cur = w; }
  }
  if (cur) lines.push(cur);
  return lines;
}

const UNI = {
  '\u2013': '-', '\u2014': '-', '\u2018': "'", '\u2019': "'", '\u201c': '"', '\u201d': '"',
  '\u2026': '...', '\u00a0': ' ', '\u2265': '>=', '\u2264': '<=', '\u00d7': 'x',
  '\u2022': '\x95', '\u00b0': '\xb0', '\u00b5': 'u',
};
function sanitize(str) {
  let out = '';
  for (const ch of String(str)) {
    if (ch.charCodeAt(0) < 128) { out += ch; continue; }
    if (UNI[ch] !== undefined) { out += UNI[ch]; continue; }
    console.error('SANITIZE: dropped ' + JSON.stringify(ch));
    out += '?';
  }
  return out;
}

function esc(s) {
  return sanitize(s).replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)');
}

const NAVY = '0.11 0.20 0.35';
const GRAY = '0.42 0.44 0.47';
const BLACK = '0.10 0.10 0.11';
const LINE = '0.72 0.74 0.77';
const HEADFILL = '0.90 0.92 0.945';
const KEYFILL = '0.955 0.962 0.972';

class Doc {
  constructor(meta) {
    this.meta = meta;
    this.pages = [];
    this.toc = [];
    this.fnCounter = 0;
    this.page = null;
    this.y = 0;
  }
  newPage() {
    this.page = { ops: [], fns: [], fnReserve: 0 };
    this.pages.push(this.page);
    this.y = TOP;
    if (this.pages.length > 1) this.pageHeader();
  }
  pageHeader() {
    const y = A4H - 34;
    this.text(ML, y, this.meta.company, 8, true, NAVY);
    const right = this.meta.docId + '  Rev ' + this.meta.rev;
    this.text(A4W - MR - textWidth(right, 8, false), y, right, 8, false, GRAY);
    this.line(ML, y - 6, A4W - MR, y - 6, 0.6, LINE);
    this.y = y - 24;
  }
  bottom() {
    return BOTTOM + (this.page ? this.page.fnReserve : 0);
  }
  ensure(h) {
    if (this.y - h < this.bottom()) this.newPage();
  }
  fnRef() {
    this.fnCounter += 1;
    return '(' + this.fnCounter + ')';
  }
  fn(marker, txt) {
    const size = 7.6, lh = size * 1.32;
    const lines = wrap(marker + '  ' + txt, size, false, CW - 4);
    const h = lines.length * lh + (this.page.fns.length ? 1 : 9);
    this.page.fns.push({ lines, lh, size });
    this.page.fnReserve += h;
    if (this.y < this.bottom()) console.error('FOOTNOTE OVERFLOW on page ' + this.pages.length);
  }
  bullets(items, opts) {
    const o = opts || {};
    const size = o.size || 9.5, lh = size * 1.38, ind = o.indent || 12;
    for (const it of items) {
      const lines = wrap(it, size, false, CW - ind - 10);
      this.ensure(lines.length * lh + 2);
      lines.forEach((ln, i) => {
        this.y -= lh;
        if (i === 0) this.text(ML + ind, this.y, '\u2022', size, false, GRAY);
        this.text(ML + ind + 11, this.y, ln, size, false, o.color);
      });
      this.y -= 2.5;
    }
    this.y -= (o.after !== undefined ? o.after : 4);
  }
  note(txt, opts) {
    const o = opts || {};
    const size = 8.8, lh = size * 1.4, pad = 7;
    const lines = wrap(txt, size, false, CW - 2 * pad - 10);
    const h = lines.length * lh + 2 * pad;
    this.ensure(h + 8);
    const top = this.y;
    this.rect(ML, top - h, CW, h, o.fill || KEYFILL);
    this.line(ML, top - h, ML, top, 2.2, o.accent || NAVY);
    let ty = top - pad - size * 0.9;
    for (const ln of lines) {
      this.text(ML + pad + 6, ty, ln, size, o.bold, BLACK);
      ty -= lh;
    }
    this.y = top - h - 9;
  }
  text(x, y, str, size, bold, color) {
    const f = bold === 'i' ? 'F3' : bold ? 'F2' : 'F1';
    this.page.ops.push(`BT ${color || BLACK} rg /${f} ${size} Tf 1 0 0 1 ${x.toFixed(2)} ${y.toFixed(2)} Tm (${esc(str)}) Tj ET`);
  }
  rect(x, y, w, h, fill) {
    this.page.ops.push(`${fill} rg ${x.toFixed(2)} ${y.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re f`);
  }
  line(x1, y1, x2, y2, w, color) {
    this.page.ops.push(`${color} RG ${w} w ${x1.toFixed(2)} ${y1.toFixed(2)} m ${x2.toFixed(2)} ${y2.toFixed(2)} l S`);
  }
  box(x, y, w, h, lw, color) {
    this.page.ops.push(`${color} RG ${lw} w ${x.toFixed(2)} ${y.toFixed(2)} ${w.toFixed(2)} ${h.toFixed(2)} re S`);
  }

  para(str, opts) {
    const o = opts || {};
    const size = o.size || 9.5;
    const lh = size * 1.38;
    const lines = wrap(str, size, o.bold, o.width || CW);
    this.ensure(lines.length * lh + 4);
    for (const ln of lines) {
      this.y -= lh;
      this.text(ML + (o.indent || 0), this.y, ln, size, o.bold, o.color);
    }
    this.y -= o.after !== undefined ? o.after : 6;
  }

  h1(num, title, brk, tocKey) {
    if (brk || this.y < BOTTOM + 120) this.newPage();
    else this.y -= 16;
    if (tocKey !== false) this.toc.push({ label: (num ? num + '  ' : '') + title, page: this.pages.length });
    this.y -= 15;
    this.text(ML, this.y, (num ? num + '   ' : '') + title, 13, true, NAVY);
    this.y -= 6;
    this.line(ML, this.y, A4W - MR, this.y, 0.8, NAVY);
    this.y -= 14;
  }

  h2(txt) {
    this.ensure(60);
    this.y -= 18;
    this.text(ML, this.y, txt, 10.5, true, BLACK);
    this.y -= 12;
  }

  tcap(txt) {
    this.ensure(50);
    this.y -= 11;
    this.text(ML, this.y, txt, 8, 'i', GRAY);
    this.y -= 7;
  }

  cellLines(row, widths, size, boldRow) {
    return row.map((c, i) => wrap(c, size, boldRow, widths[i] - 9));
  }

  table(widths, header, rows, opts) {
    const o = opts || {};
    const size = o.size || 8.6;
    const lh = size * 1.34;
    const padV = 3.4, padH = 4.5;
    const total = widths.reduce((a, b) => a + b, 0);
    const scale = CW / total;
    const W = widths.map(w => w * scale);

    const drawRow = (cells, bold, fill, keyCol) => {
      const linesPer = cells.map((c, i) => wrap(c, size, bold || (keyCol && i === 0), W[i] - 2 * padH));
      const h = Math.max(...linesPer.map(l => l.length)) * lh + 2 * padV;
      this.ensure(h + 2);
      let x = ML;
      const yTop = this.y;
      for (let i = 0; i < cells.length; i++) {
        const f = fill || (keyCol && i === 0 ? KEYFILL : null);
        if (f) this.rect(x, yTop - h, W[i], h, f);
        this.box(x, yTop - h, W[i], h, 0.5, LINE);
        let ty = yTop - padV - size * 0.92;
        for (const ln of linesPer[i]) {
          this.text(x + padH, ty, ln, size, bold || (keyCol && i === 0), bold ? BLACK : undefined);
          ty -= lh;
        }
        x += W[i];
      }
      this.y = yTop - h;
      return h;
    };

    const rowH = (cells, bold) => Math.max(...cells.map((c, i) => wrap(c, size, bold || (o.keyCol && i === 0), W[i] - 2 * padH).length)) * lh + 2 * padV;
    const headerH = header ? rowH(header, true) : 0;
    const totalH = headerH + rows.reduce((a, r) => a + rowH(r, false), 0);
    if (totalH < TOP - this.bottom() - 60) this.ensure(totalH + 6);
    else this.ensure(headerH + 30);
    if (header) drawRow(header, true, HEADFILL);
    for (const r of rows) {
      if (this.y - 40 < this.bottom() && header) {
        this.newPage();
        drawRow(header, true, HEADFILL);
      }
      drawRow(r, false, null, o.keyCol);
    }
    this.y -= 9;
  }

  reqs(rows) {
    this.table([64, 418], null, rows, { keyCol: true, size: 8.8 });
  }

  kv(rows, keyW) {
    this.table([keyW || 118, 364], null, rows, { keyCol: true, size: 8.8 });
  }

  tocBlock(entries) {
    this.y -= 4;
    for (const e of entries) {
      this.y -= 14.5;
      this.text(ML + 2, this.y, e.label, 9.5, false);
      const pn = String(e.page);
      const lx = ML + 2 + textWidth(e.label, 9.5, false) + 6;
      const rx = A4W - MR - textWidth(pn, 9.5, false) - 4;
      let dots = '';
      const dotW = textWidth('. ', 8, false);
      for (let x = 0; x < (rx - lx - 4) / dotW; x++) dots += '. ';
      this.text(lx, this.y, dots, 8, false, LINE);
      this.text(A4W - MR - textWidth(pn, 9.5, false), this.y, pn, 9.5, false);
    }
    this.y -= 8;
  }

  finalizeFooters() {
    const n = this.pages.length;
    this.pages.forEach((pg, i) => {
      this.page = pg;
      const y = 40;
      this.line(ML, y + 10, A4W - MR, y + 10, 0.6, LINE);
      this.text(ML, y, this.meta.footerLeft, 7.5, false, GRAY);
      const mid = this.meta.docId + '  Rev ' + this.meta.rev;
      this.text(ML + (CW - textWidth(mid, 7.5, false)) / 2, y, mid, 7.5, false, GRAY);
      if (pg.fns.length) {
        let fy = 56 + pg.fnReserve - 9;
        this.line(ML, fy + 4, ML + 150, fy + 4, 0.6, LINE);
        for (const f of pg.fns) {
          for (const ln of f.lines) {
            this.text(ML, fy - f.size * 0.9, ln, f.size, false, GRAY);
            fy -= f.lh;
          }
          fy -= 1;
        }
      }
      const pn = 'Page ' + (i + 1) + ' of ' + n;
      this.text(A4W - MR - textWidth(pn, 7.5, false), y, pn, 7.5, false, GRAY);
    });
  }
}

function assemble(pagesList) {
  const objs = [];
  const pageObjIds = [];
  let next = 3;
  const fontIds = {};
  const contents = [];
  for (const pg of pagesList) {
    pageObjIds.push(next);
    contents.push(next + 1);
    next += 2;
  }
  fontIds.F1 = next++; fontIds.F2 = next++; fontIds.F3 = next++;

  objs[1] = '<< /Type /Catalog /Pages 2 0 R >>';
  objs[2] = `<< /Type /Pages /Kids [${pageObjIds.map(i => i + ' 0 R').join(' ')}] /Count ${pageObjIds.length} >>`;
  pagesList.forEach((pg, i) => {
    objs[pageObjIds[i]] = `<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${A4W} ${A4H}] /Resources << /Font << /F1 ${fontIds.F1} 0 R /F2 ${fontIds.F2} 0 R /F3 ${fontIds.F3} 0 R >> >> /Contents ${contents[i]} 0 R >>`;
    const stream = pg.ops.join('\n');
    objs[contents[i]] = { stream };
  });
  objs[fontIds.F1] = '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>';
  objs[fontIds.F2] = '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>';
  objs[fontIds.F3] = '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Oblique /Encoding /WinAnsiEncoding >>';

  let out = '%PDF-1.4\n%\xE2\xE3\xCF\xD3\n';
  const offsets = [];
  for (let i = 1; i < objs.length; i++) {
    offsets[i] = Buffer.byteLength(out, 'latin1');
    const o = objs[i];
    if (o && o.stream !== undefined) {
      const len = Buffer.byteLength(o.stream, 'latin1');
      out += `${i} 0 obj\n<< /Length ${len} >>\nstream\n${o.stream}\nendstream\nendobj\n`;
    } else {
      out += `${i} 0 obj\n${o}\nendobj\n`;
    }
  }
  const xrefPos = Buffer.byteLength(out, 'latin1');
  const count = objs.length;
  out += `xref\n0 ${count}\n0000000000 65535 f \n`;
  for (let i = 1; i < count; i++) out += String(offsets[i]).padStart(10, '0') + ' 00000 n \n';
  out += `trailer\n<< /Size ${count} /Root 1 0 R >>\nstartxref\n${xrefPos}\n%%EOF\n`;
  return Buffer.from(out, 'latin1');
}

module.exports = { Doc, assemble, textWidth, A4W, A4H, ML, MR, CW, NAVY, GRAY, BLACK, LINE, KEYFILL };
