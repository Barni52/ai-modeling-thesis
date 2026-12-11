'use strict';

const { Doc, GRAY, BLACK } = require('./pdf-engine.js');
const { customerHead, write } = require('./common.js');

function build(tocEntries) {
  const d = new Doc({
    company: 'Corveth Group Services Ltd',
    docId: 'CG-FO-2027-118',
    rev: 'B',
    footerLeft: 'Corveth Group  |  Site fit-out specification  |  Commercial in confidence',
  });

  customerHead(d, 'Site Fit-out Specification', 'Facilities and IT Services');
  d.para('Brentmoor Park Workstation Refresh', { size: 15.5, bold: true, after: 2 });
  d.para('Selection and sizing rules for tower, display, dock and standby supply at each desk', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Document no.', 'CG-FO-2027-118'],
    ['Revision', 'B'],
    ['Date', '2026-08-24'],
    ['Site', 'Brentmoor Park, Units 7 and 8'],
    ['Positions in scope', '412 desks across four floors'],
    ['Supplier catalogue', 'Kelvara VANTIS 5200, catalogue issue 2026-2'],
    ['Prepared by', 'Facilities and IT Services, Reading'],
    ['Approved by', 'Head of Workplace Technology'],
  ]);

  d.h2('Contents');
  d.tocBlock(tocEntries.length ? tocEntries : [{ label: 'placeholder', page: 1 }]);

  d.h1('1', 'Purpose and scope', false);
  d.para('This specification tells the fit-out contractor and the internal build team how to select and size the equipment at each of the 412 desk positions in the Brentmoor Park refresh. It covers four items that are bought separately and are quoted on separate lines of the supplier order: the tower, the display, the dock and the standby supply. It does not cover furniture, network cabling or the floor boxes, which are specified in CG-FO-2027-101.');
  d.para('All catalogue codes and all figures in this document are taken from the supplier catalogue named above. Where a figure is needed for sizing and the catalogue gives a range, the higher end of the range is used. Positions that cannot be built inside the rules in Section 10 are referred to the document owner and are quoted individually.');

  d.h1('2', 'What is fitted at a position', false);
  d.para('A desk position is made up of one tower, one display, one dock and one standby supply. The four items are connected in a chain: the display is not plugged into the tower, it is plugged into the dock, and the dock takes its feed from the graphics card in the tower. The standby supply carries all three.');
  d.tcap('Table 2-1   Items at a position');
  d.table([90, 130, 262], ['Item', 'Bought as', 'Selected in'], [
    ['Tower', 'One line, built to order with a processor, a graphics card and one to four drives', 'Section 3'],
    ['Display', 'One line', 'Section 4'],
    ['Dock', 'One line', 'Section 5'],
    ['Standby supply', 'One line', 'Section 8'],
  ]);
  d.note('Nothing in this document allows a position to be fitted without a dock. The dock carries the wired network and the desk power for the display, and the network sockets in the floor boxes are wired for it.');

  d.h1('3', 'The tower', false);
  d.para('Three tower bodies are catalogued. The body decides which graphics cards fit, which supplies fit, and whether the auxiliary power port for the larger dock is present.');
  d.tcap('Table 3-1   Tower bodies');
  d.table([104, 88, 96, 90, 104], ['Tower', 'Base draw', 'Auxiliary port', 'Card length', 'Supplies that fit'], [
    ['TW-5110 Compact', '55 W', 'No', '180 mm', 'PU-5710, PU-5730, PU-5750'],
    ['TW-5130 Standard', '70 W', 'Yes', '280 mm', 'PU-5710, PU-5730, PU-5750, PU-5770'],
    ['TW-5150 Extended', '85 W', 'Yes', '340 mm', 'All five'],
  ]);
  d.para('The base draw covers the body, the board, the standard fans and the front panel. It does not include the processor, the graphics card or the drives, which are added to it in Section 7.');
  d.tcap('Table 3-2   Processors');
  d.table([104, 88, 290], ['Processor', 'Draw', 'Notes'], [
    ['CP-5310', '65 W', 'Office build.'],
    ['CP-5330', '105 W', ''],
    ['CP-5350', '150 W', ''],
    ['CP-5370', '205 W', 'Fits all three bodies.'],
  ]);
  d.tcap('Table 3-3   Graphics cards');
  d.table([98, 74, 62, 130, 118], ['Card', 'Draw', 'Length', 'Outputs', 'Bodies it fits'], [
    ['GA-5210 Compact', '45 W', '170 mm', '2 x Veltra 2, 1 x Corium', 'All three'],
    ['GA-5230 Studio', '180 W', '265 mm', '3 x Veltra 3', 'TW-5130, TW-5150'],
    ['GA-5250 Studio Pro', '300 W', '275 mm', '4 x Veltra 3, 1 x Corium', 'TW-5130, TW-5150'],
    ['GA-5270 Render', '420 W', '330 mm', '4 x Veltra 3', 'TW-5150 only'],
  ]);
  d.tcap('Table 3-4   Drives');
  d.table([104, 88, 290], ['Drive', 'Draw each', 'Notes'], [
    ['DR-5410 Spinning', '9 W', 'Bulk storage.'],
    ['DR-5430 Solid state', '6 W', 'Standard fit for the refresh.'],
  ]);
  d.para('A tower carries one to four drives. Drives of the two types can be mixed in one tower, and the draw of each drive is counted separately in the sizing of Section 7.');

  d.h1('4', 'Displays', false);
  d.para('Four displays are catalogued. Each one accepts a fixed set of link types on its input, and each one needs a fixed number of link lanes for the resolution and refresh rate it is driven at. Both figures matter when the dock is chosen in Section 6.');
  d.tcap('Table 4-1   Displays');
  d.table([104, 96, 84, 74, 68, 74], ['Display', 'Resolution', 'Refresh', 'Lanes', 'Draw', 'Inputs'], [
    ['MN-5410 24 in', '1920 x 1200', '60 Hz', '1', '22 W', 'Veltra 2, Corium'],
    ['MN-5430 27 in', '2560 x 1440', '75 Hz', '2', '28 W', 'Veltra 2, Veltra 3'],
    ['MN-5450 32 in', '3840 x 2160', '60 Hz', '4', '45 W', 'Veltra 3'],
    ['MN-5470 34 in wide', '3440 x 1440', '120 Hz', '4', '38 W', 'Veltra 3'],
  ]);
  d.para('The lane figures are the supplier figures for the resolution and refresh rate printed in the same row. Displays are driven at their catalogue resolution and refresh rate at this site; no position is specified at a reduced rate to save lanes.');

  d.h1('5', 'Docks and link types', false);
  d.para('Three link types appear in the catalogue. They are not interchangeable and there are no adapters in the fit-out: a socket accepts the type it is built for and nothing else.');
  d.bullets([
    'Veltra 2 is the earlier link. It carries at most two lanes.',
    'Veltra 3 is the current link. It carries up to eight lanes. A Veltra 3 plug does not fit a Veltra 2 socket.',
    'Corium is the legacy single-lane link kept for the older displays. It carries one lane.',
  ]);
  d.para('A dock converts between the link it receives from the graphics card and the link it presents to the display, so the two do not have to be the same type. What the dock cannot do is create bandwidth: the number of lanes it carries is fixed by the model.');
  d.tcap('Table 5-1   Docks');
  d.table([104, 100, 108, 78, 92], ['Dock', 'Host link', 'Display output', 'Lanes', 'Draw'], [
    ['DK-5510 Basic', 'Veltra 2', 'Veltra 2, Corium', '2', '12 W'],
    ['DK-5530 Standard', 'Veltra 3', 'Veltra 3', '4', '18 W'],
    ['DK-5550 Pro', 'Veltra 3', 'Veltra 3, Veltra 2', '8', '26 W'],
  ]);
  d.para('The DK-5550 draws its power from the auxiliary power port of the tower and can only be fitted to a body that has one. The two smaller docks use their own power brick.');

  d.h1('6', 'Connecting a display through a dock', false);
  d.para('Three things have to hold at once for a position to work, and they are checked in this order when a position is quoted.');
  d.reqs([
    ['First', 'The host link of the dock must be a link type that the graphics card has an output for. A DK-5510 therefore needs a card with a Veltra 2 output, and the two larger docks need a card with a Veltra 3 output.'],
    ['Second', 'The display output of the dock must be a link type that the display accepts on its input.'],
    ['Third', 'The dock must carry at least as many lanes as the display needs for its resolution and refresh rate.'],
  ]);
  d.para('The three checks are independent of one another and a position has to pass all three. Two examples of positions that fail: a GA-5230 card with a DK-5510 dock fails the first check, because the card has no Veltra 2 output; a DK-5510 dock with an MN-5450 display fails the second and the third, because the display takes Veltra 3 only and needs four lanes.');

  d.h1('7', 'Sizing the tower supply', false);
  d.para('The supply in a tower is sized from the equipment inside that tower. It is not sized from the display or the dock, which are carried by the standby supply and not by the tower.');
  d.h2('7.1  Total continuous draw');
  d.para('The total continuous draw of a tower is the sum of four figures:');
  d.bullets([
    'the base draw of the tower body, from Table 3-1;',
    'the draw of the processor, from Table 3-2;',
    'the draw of the graphics card, from Table 3-3;',
    'the draw of each fitted drive, from Table 3-4, counted once per drive.',
  ]);
  d.h2('7.2  Required supply size');
  d.para('The total continuous draw is multiplied by a headroom factor of 1.35, which covers the start-up surge of the drives and the loss of capacity of a supply over its service life. The result is rounded up to the next size in the supply catalogue. That size is the required supply size, and it is the smallest supply that may be fitted; a larger one from the same table may be fitted where the tower body has room for it.');
  d.tcap('Table 7-1   Supply catalogue');
  d.table([120, 110, 252], ['Supply', 'Size', 'Bodies it fits'], [
    ['PU-5710', '450 W', 'All three'],
    ['PU-5730', '650 W', 'All three'],
    ['PU-5750', '850 W', 'All three'],
    ['PU-5770', '1000 W', 'TW-5130, TW-5150'],
    ['PU-5790', '1200 W', 'TW-5150 only'],
  ]);
  d.para('Rounding is always upward and always to a size that is in the table. A computed figure of 653 W is rounded to 850 W, because 650 W is below the computed figure and 850 W is the next size above it. A computed figure that lands exactly on a catalogue size takes that size.');
  d.h2('7.3  Worked sizing');
  d.para('A design position with the extended body, the 150 W processor, the Studio Pro card and two solid state drives:');
  d.kv([
    ['Base draw', 'TW-5150, 85 W'],
    ['Processor', 'CP-5350, 150 W'],
    ['Graphics', 'GA-5250, 300 W'],
    ['Drives', '2 x DR-5430, 12 W'],
    ['Total continuous draw', '547 W'],
    ['With headroom', '547 x 1.35 = 738.45 W'],
    ['Required supply size', '850 W, so PU-5750'],
  ], 140);

  d.h1('8', 'Sizing the standby supply', false);
  d.para('The standby supply at a position carries the tower, the display and the dock. Its load is the total continuous draw of the tower from Section 7.1, plus the draw of the display from Table 4-1, plus the draw of the dock from Table 5-1. The headroom factor of Section 7.2 is not applied here: it belongs to the sizing of the supply inside the tower and is not carried through to the standby supply.');
  d.para('The load must not exceed the output rating of the standby supply.');
  d.tcap('Table 8-1   Standby supplies');
  d.table([120, 110, 130, 122], ['Standby supply', 'Output rating', 'Socket needed', 'Runtime at rating'], [
    ['UP-5610', '350 W', '10 A', '9 minutes'],
    ['UP-5630', '700 W', '10 A', '8 minutes'],
    ['UP-5650', '1200 W', '16 A', '7 minutes'],
    ['UP-5670', '2000 W', '16 A', '6 minutes'],
  ]);
  d.para('The runtime column is for information. No position at this site is specified on runtime, because the shutdown script runs inside two minutes.', { size: 8.8, color: GRAY });

  d.h1('9', 'Electrical supply at the desk', false);
  d.para('Each desk position has one of two socket types in its floor box, and the type is fixed by the floor box that is already installed. A standby supply that needs a 16 A socket cannot be fitted at a position that has a 10 A socket, and rewiring a floor box is out of scope for the refresh.');
  d.tcap('Table 9-1   Socket types by area');
  d.table([160, 120, 202], ['Area', 'Socket type', 'Positions'], [
    ['Unit 7, ground and first floor', '10 A', '188'],
    ['Unit 7, second floor', '16 A', '64'],
    ['Unit 8, ground floor', '10 A', '96'],
    ['Unit 8, first floor', '16 A', '64'],
  ]);

  d.h1('10', 'Requirements', false);
  d.para('The requirements below apply to every position at the site.');
  d.reqs([
    ['R-101', 'A position is fitted with exactly one tower, one display, one dock and one standby supply.'],
    ['R-102', 'A tower carries one processor, one graphics card and between one and four drives.'],
    ['R-103', 'The graphics card must be one that fits the tower body, as listed in Table 3-3.'],
    ['R-104', 'The host link of the dock must be a link type that the graphics card has an output for.'],
    ['R-105', 'The display output of the dock must be a link type that the display accepts.'],
    ['R-106', 'The number of lanes carried by the dock must be at least the number of lanes the display needs.'],
    ['R-107', 'The DK-5550 dock may only be fitted to a tower body that has the auxiliary power port, which is TW-5130 and TW-5150.'],
    ['R-108', 'The total continuous draw of a tower is the sum of the body base draw, the processor draw, the graphics card draw and the draw of each fitted drive.'],
    ['R-109', 'The required supply size is the total continuous draw multiplied by 1.35 and rounded up to the next size in Table 7-1.'],
    ['R-110', 'The supply fitted must not be smaller than the required supply size, and must be a supply that fits the tower body.'],
    ['R-111', 'The load on the standby supply is the total continuous draw of the tower plus the display draw plus the dock draw, and must not exceed the output rating of the standby supply.'],
    ['R-112', 'The standby supply must not need a socket type heavier than the socket installed at the position.'],
  ]);

  d.h1('11', 'Standard positions', false);
  d.para('Two standard positions are quoted for the refresh. They are given here so that the contractor can price the bulk of the site without working through Sections 3 to 9 for every desk. Positions that do not fit either standard are specified individually by the document owner.');
  d.tcap('Table 11-1   Standard positions');
  d.table([130, 176, 176], ['Item', 'Office position (338 desks)', 'Design position (74 desks)'], [
    ['Tower body', 'TW-5110 Compact', 'TW-5150 Extended'],
    ['Processor', 'CP-5310, 65 W', 'CP-5350, 150 W'],
    ['Graphics card', 'GA-5210 Compact', 'GA-5250 Studio Pro'],
    ['Drives', '1 x DR-5430', '2 x DR-5430'],
    ['Total continuous draw', '171 W', '547 W'],
    ['Required supply size', '450 W, PU-5710', '850 W, PU-5750'],
    ['Display', 'MN-5410 24 in', 'MN-5450 32 in'],
    ['Dock', 'DK-5510 Basic', 'DK-5530 Standard'],
    ['Standby supply load', '205 W', '610 W'],
    ['Standby supply', 'UP-5610, 350 W', 'UP-5630, 700 W'],
    ['Socket needed', '10 A', '10 A'],
  ]);
  d.para('The design positions are all on the second floor of Unit 7 and on the first floor of Unit 8, both of which have 16 A sockets. The standard design position is nevertheless specified with a supply that runs on a 10 A socket, so that a design position can be moved to a 10 A desk without a change of standby supply.');

  d.h1('12', 'Programme', false);
  d.para('The refresh runs in four waves, one per floor, with the first wave delivered in the week beginning 2026-10-05. Each wave is surveyed two weeks ahead of delivery, and the survey confirms the socket type at every position in the wave against Table 9-1. Discrepancies found in the survey are raised with the document owner and not resolved on site.');
  d.tcap('Table 12-1   Waves');
  d.table([120, 140, 110, 112], ['Wave', 'Area', 'Positions', 'Delivery week'], [
    ['1', 'Unit 7, ground floor', '96', '2026-10-05'],
    ['2', 'Unit 7, first floor', '92', '2026-10-19'],
    ['3', 'Unit 7, second floor', '64', '2026-11-02'],
    ['4', 'Unit 8, both floors', '160', '2026-11-16'],
  ]);
  d.tcap('Table 12-2   Revision history');
  d.table([46, 76, 360], ['Rev', 'Date', 'Change'], [
    ['A', '2026-07-30', 'First issue for tender.'],
    ['B', '2026-08-24', 'Headroom factor corrected from 1.25 to 1.35 after the supplier updated the catalogue. Standard positions re-sized. Socket table added.'],
  ]);
  d.para('Document owner: Facilities and IT Services, Brentmoor Park. Queries in writing only.', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

let doc = build([]);
doc = build(doc.toc);
write(doc, 'd4_CG-FO-2027-118_site_fitout_specification.pdf');
