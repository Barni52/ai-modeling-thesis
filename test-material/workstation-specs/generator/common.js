'use strict';

const { textWidth, A4W, A4H, ML, MR, CW, NAVY, GRAY, BLACK, LINE } = require('./pdf-engine.js');

const VENDOR = 'Kelvara Systems B.V.';
const VENDOR_ADDR = 'Kelvara Systems B.V.  |  Havenweg 41  |  2627 AB Delft  |  Netherlands';
const CUSTOMER = 'Corveth Group';
const CUSTOMER_ADDR = 'Corveth Group Services Ltd  |  Brentmoor Park, Unit 7  |  Reading RG2 9XT  |  United Kingdom';

// Vendor letterhead: navy band, used for the ordering guides and the engineering documents.
function vendorHead(d, docType, sub) {
  d.newPage();
  d.rect(ML, A4H - 96, CW, 40, NAVY);
  d.text(ML + 14, A4H - 78, 'KELVARA', 17, true, '1 1 1');
  d.text(ML + 14 + textWidth('KELVARA', 17, true) + 8, A4H - 78, 'SYSTEMS', 17, false, '0.72 0.80 0.92');
  d.text(A4W - MR - 14 - textWidth(VENDOR_ADDR, 7, false), A4H - 76, VENDOR_ADDR, 7, false, '0.82 0.87 0.95');
  d.y = A4H - 122;
  d.text(ML, d.y, docType.toUpperCase(), 10, true, NAVY);
  if (sub) d.text(A4W - MR - textWidth(sub, 8, false), d.y, sub, 8, false, GRAY);
  d.y -= 8;
}

// Customer letterhead: no band, ruled block, so the buyer-side documents read differently.
function customerHead(d, docType, sub) {
  d.newPage();
  d.y = A4H - 72;
  let x = ML;
  for (const ch of 'CORVETH') {
    d.text(x, d.y, ch, 15, true, BLACK);
    x += textWidth(ch, 15, true) + 2.6;
  }
  d.text(x + 6, d.y, 'GROUP', 15, false, GRAY);
  d.text(A4W - MR - textWidth(CUSTOMER_ADDR, 7, false), d.y + 2, CUSTOMER_ADDR, 7, false, GRAY);
  d.y -= 9;
  d.line(ML, d.y, A4W - MR, d.y, 1.4, BLACK);
  d.y -= 20;
  d.text(ML, d.y, docType.toUpperCase(), 10, true, BLACK);
  if (sub) d.text(A4W - MR - textWidth(sub, 8, false), d.y, sub, 8, false, GRAY);
  d.y -= 8;
}

function write(d, filename) {
  const fs = require('fs');
  const { assemble } = require('./pdf-engine.js');
  d.finalizeFooters();
  const buf = assemble(d.pages);
  fs.writeFileSync(__dirname + '/../' + filename, buf);
  console.log(filename.padEnd(52), d.pages.length + ' pages', (buf.length / 1024).toFixed(0) + ' kB');
}

module.exports = { vendorHead, customerHead, write, VENDOR, CUSTOMER };
