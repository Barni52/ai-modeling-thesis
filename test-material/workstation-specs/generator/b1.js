'use strict';

const { Doc, GRAY, NAVY } = require('./pdf-engine.js');
const { vendorHead, write } = require('./common.js');

const KEYBOARD = [
  ['KB-1201', 'US English (ANSI)'], ['KB-1202', 'UK English (ISO)'],
  ['KB-1203', 'German (T1)'], ['KB-1204', 'German (Swiss)'],
  ['KB-1205', 'French (AZERTY)'], ['KB-1206', 'French (Belgian)'],
  ['KB-1207', 'French (Canadian)'], ['KB-1208', 'Italian'],
  ['KB-1209', 'Spanish (Spain)'], ['KB-1210', 'Spanish (Latin American)'],
  ['KB-1211', 'Portuguese (Portugal)'], ['KB-1212', 'Portuguese (Brazil ABNT2)'],
  ['KB-1213', 'Dutch'], ['KB-1214', 'Danish'],
  ['KB-1215', 'Norwegian'], ['KB-1216', 'Swedish / Finnish'],
  ['KB-1217', 'Icelandic'], ['KB-1218', 'Polish (Programmers)'],
  ['KB-1219', 'Czech'], ['KB-1220', 'Slovak'],
  ['KB-1221', 'Hungarian'], ['KB-1222', 'Romanian'],
  ['KB-1223', 'Turkish (Q)'], ['KB-1224', 'Turkish (F)'],
  ['KB-1225', 'Greek'], ['KB-1226', 'Russian (Cyrillic)'],
  ['KB-1227', 'Hebrew'], ['KB-1228', 'Japanese (JIS)'],
];

const LANGS = [
  ['LG-1301', 'English (United States)'], ['LG-1302', 'English (United Kingdom)'],
  ['LG-1303', 'German'], ['LG-1304', 'French'], ['LG-1305', 'Italian'],
  ['LG-1306', 'Spanish'], ['LG-1307', 'Portuguese (Brazil)'], ['LG-1308', 'Dutch'],
  ['LG-1309', 'Danish'], ['LG-1310', 'Norwegian'], ['LG-1311', 'Swedish'],
  ['LG-1312', 'Finnish'], ['LG-1313', 'Polish'], ['LG-1314', 'Czech'],
  ['LG-1315', 'Hungarian'], ['LG-1316', 'Romanian'], ['LG-1317', 'Turkish'],
  ['LG-1318', 'Greek'], ['LG-1319', 'Japanese'], ['LG-1320', 'Korean'],
];

const DOCLANGS = [
  ['DL-1401', 'English'], ['DL-1402', 'German'], ['DL-1403', 'French'],
  ['DL-1404', 'Italian'], ['DL-1405', 'Spanish'], ['DL-1406', 'Dutch'],
  ['DL-1407', 'Danish'], ['DL-1408', 'Swedish'], ['DL-1409', 'Polish'],
  ['DL-1410', 'Czech'], ['DL-1411', 'Turkish'], ['DL-1412', 'Japanese'],
];

const TZ = [
  ['TZ-1501', 'Coordinated Universal Time'], ['TZ-1502', 'Western European Time'],
  ['TZ-1503', 'Central European Time'], ['TZ-1504', 'Eastern European Time'],
  ['TZ-1505', 'Turkey Time'], ['TZ-1506', 'Eastern Standard Time'],
  ['TZ-1507', 'Central Standard Time'], ['TZ-1508', 'Mountain Standard Time'],
  ['TZ-1509', 'Pacific Standard Time'], ['TZ-1510', 'Japan Standard Time'],
];

const REGIONS = [
  ['SR-1601', 'Nordic'], ['SR-1602', 'Baltic'], ['SR-1603', 'Central Europe West'],
  ['SR-1604', 'Central Europe East'], ['SR-1605', 'Iberia'], ['SR-1606', 'Italy and Malta'],
  ['SR-1607', 'France and Monaco'], ['SR-1608', 'Benelux'],
  ['SR-1609', 'United Kingdom and Ireland'], ['SR-1610', 'Southeast Europe'],
  ['SR-1611', 'Turkey and Caucasus'], ['SR-1612', 'North America East'],
  ['SR-1613', 'North America West'], ['SR-1614', 'Japan'],
  ['SR-1615', 'Australia and New Zealand'],
];

function pairRows(list) {
  const rows = [];
  const half = Math.ceil(list.length / 2);
  for (let i = 0; i < half; i++) {
    const a = list[i], b = list[i + half];
    rows.push([a[0], a[1], b ? b[0] : '', b ? b[1] : '']);
  }
  return rows;
}

function build(tocEntries) {
  const d = new Doc({
    company: 'Kelvara Systems B.V.',
    docId: 'KS-OG-1000-02',
    rev: 'D',
    footerLeft: 'Ordering guide  |  Prices and codes subject to change without notice',
  });

  vendorHead(d, 'Ordering Guide', 'Section 2 of 5');
  d.para('VANTIS 1000 Desk and Rack Workstations', { size: 16, bold: true, after: 2 });
  d.para('Finishes, peripherals, locale, identification and service selections', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Document no.', 'KS-OG-1000-02'],
    ['Revision', 'D'],
    ['Issue date', '2026-07-20'],
    ['Applies to', 'VANTIS 1010, 1030 and 1050 order codes placed from 2026-08-01'],
    ['Supersedes', 'KS-OG-1000-02 Rev C (2026-02-11)'],
    ['Issued by', 'Product Marketing, Delft'],
    ['Order desk', 'orders@kelvara-systems.example  |  +31 15 555 0140'],
  ]);

  d.h2('Contents');
  d.tocBlock(tocEntries.length ? tocEntries : [{ label: 'placeholder', page: 1 }]);

  d.h1('1', 'About this section', false);
  d.para('The VANTIS 1000 ordering guide is issued in five sections. Section 1 covers the tower platforms and their processor, memory and storage build codes. This section, Section 2, covers everything that can be selected around that build: enclosure appearance, internal cabling, peripherals, preinstalled software and locale, identification and labelling, service cover, and packaging and delivery. Sections 3 to 5 cover displays, networking accessories and spare parts respectively.');
  d.para('Selections in this section are independent of one another unless a restriction is listed in Section 10. A quotation can therefore be assembled by working down the tables in order and choosing one value from each line. Every line is stated on the order, and the order desk queries any line that is left open.');
  d.para('Codes printed in this guide are order codes. They are not stock numbers and they are not printed on the product label. Order codes remain valid for the life of a revision; where a code is withdrawn it is listed in the revision history and is not reissued for a different item.');

  d.h1('2', 'How the tables are laid out', false);
  d.para('Each line in the tables below is one selection that the customer makes. The left column gives the reference used in this guide, the middle column names the selection, and the right column lists every value that can be ordered. Where the list of values is long it is printed as a table of its own and the right column refers to it.');
  d.bullets([
    'A single value is chosen from each line. None of the lines in this section accepts more than one value, and none of them is left open: the order states one value for every line in this section.',
    'Values are printed exactly as they appear on the order acknowledgement. Spelling, capitalisation and the wording in brackets form part of the value.',
    'Where a value is named "None", "Not Fitted" or "No Operating System", it is a value like any other and must be stated on the order if it is wanted.',
  ]);
  d.note('Colour names refer to the Kelvara finish standard KF-2 and are reproduced in the printed swatch book KS-SW-0006. Screen and print reproduction of the finish names in this guide is indicative only.');

  d.h1('3', 'Enclosure and appearance', false);
  d.para('The enclosure selections below apply to all three VANTIS 1000 platforms. The chassis form is chosen first, because four of the restrictions in Section 10 depend on it.');
  d.tcap('Table 3-1   Enclosure and appearance selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['A1', 'Chassis Form', 'Desk Tower, Compact Desk Tower, Rack Chassis 4U'],
    ['A2', 'Chassis Finish', 'Graphite Matte, Slate Grey, Arctic White, Signal Blue, Copper Bronze, Anodised Black'],
    ['A3', 'Side Panel Style', 'Solid Steel, Acoustic Foam Lined, Tempered Glass'],
    ['A4', 'Front Panel Logo', 'Etched Kelvara Mark, Customer Logo Plate, Blank Filler Plate, None'],
    ['A5', 'Dust Filter Colour', 'Charcoal, Silver, Signal Red, No Filter'],
    ['A6', 'Rack Ear Kit', 'Not Fitted, Standard Ears, Extended Ears with Cable Arm'],
    ['A7', 'Castor Kit', 'Not Fitted, Locking Castors, Heavy Duty Castors'],
    ['A8', 'Chassis Lock', 'None, Keyed Padlock Loop, Electronic Latch'],
    ['A9', 'Port Labelling', 'Icons Only, Icons and Numbers, Numbers Only, Unlabelled'],
    ['A10', 'Feet and Base', 'Standard Feet, Rubber Isolation Feet, Recessed Feet'],
  ]);
  d.para('The Customer Logo Plate is produced from artwork supplied with the first order of a revision and is held on file for repeat orders. Artwork changes are handled as a new order and add ten working days to the quoted lead time.', { size: 8.8, color: GRAY });

  d.h1('4', 'Internal fit and cabling', false);
  d.para('Internal cabling is dressed at the factory. The colour and harness selections are cosmetic and do not affect the electrical specification of the machine.');
  d.tcap('Table 4-1   Internal fit selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['B1', 'Internal Cable Management', 'Standard Ties, Sleeved Harness, Braided Harness with Labels'],
    ['B2', 'Cable Colour', 'Black, Grey, White, Blue, Yellow, Green, Signal Red'],
    ['B3', 'Cable Length Set', 'Standard, Extended, Short Rack Set'],
    ['B4', 'Spare Screw Kit', 'Not Included, Included'],
  ]);

  d.h1('5', 'Peripherals', false);
  d.para('Peripherals are packed in the same carton as the tower unless a separate delivery address is given on the order. The keyboard layout list is printed in full in Table 5-2.');
  d.tcap('Table 5-1   Peripheral selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['C1', 'Keyboard Layout', 'See Table 5-2'],
    ['C2', 'Keyboard Style', 'Full Size, Tenkeyless, Full Size with Card Reader'],
    ['C3', 'Pointing Device', 'Standard Mouse, Ergonomic Mouse, Trackball, Vertical Mouse, None'],
    ['C4', 'Monitor Stand', 'Fixed Tilt Stand, Height Adjustable Stand, Dual Arm Clamp, Wall Mount Plate, No Stand'],
    ['C5', 'Headset Option', 'None, Mono USB Headset, Stereo USB Headset, Wireless Stereo Headset'],
    ['C6', 'Camera Option', 'None, 1080p Fixed, 1080p with Privacy Shutter, 4K with Privacy Shutter'],
  ]);
  d.tcap('Table 5-2   Keyboard Layout values');
  d.table([48, 193, 48, 193], ['Code', 'Value', 'Code', 'Value'], pairRows(KEYBOARD), { size: 8.4 });
  d.para('All layouts are supplied with the legends of the layout named. The card reader variant of the keyboard is available in every layout in Table 5-2.', { size: 8.8, color: GRAY });

  d.h1('6', 'Preinstalled software and locale', false);
  d.para('The preinstalled image, the interface language, the documentation language and the default time zone are ordered separately from one another. A German interface language with English documentation is a normal order and is not queried by the order desk.');
  d.tcap('Table 6-1   Software and locale selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['D1', 'Preinstalled Image', 'Meridian Desktop 12 Standard, Meridian Desktop 12 Long Term, Meridian Desktop 12 Secure Baseline, Aurel Linux 9 Workstation, Aurel Linux 9 Minimal, No Operating System'],
    ['D2', 'Interface Language', 'See Table 6-2'],
    ['D3', 'Documentation Language', 'See Table 6-3'],
    ['D4', 'Default Time Zone', 'See Table 6-4'],
    ['D5', 'Application Bundle', 'None, Office Essentials, Engineering Essentials, Creative Essentials, Full Suite'],
    ['D6', 'Disk Encryption Preset', 'Off, Standard Volume Encryption, Full Disk with Escrow'],
    ['D7', 'Local Administrator Policy', 'Vendor Default, Customer Supplied Policy File, Locked Down Baseline'],
  ]);
  d.tcap('Table 6-2   Interface Language values');
  d.table([60, 180, 60, 180], ['Code', 'Value', 'Code', 'Value'], pairRows(LANGS), { size: 8.4 });
  d.tcap('Table 6-3   Documentation Language values');
  d.table([60, 180, 60, 180], ['Code', 'Value', 'Code', 'Value'], pairRows(DOCLANGS), { size: 8.4 });
  d.tcap('Table 6-4   Default Time Zone values');
  d.table([60, 180, 60, 180], ['Code', 'Value', 'Code', 'Value'], pairRows(TZ), { size: 8.4 });
  d.para('The interface language list follows the Meridian Desktop 12 language pack list. Aurel Linux 9 images are supplied with the full language pack set installed and the ordered interface language selected as the default.', { size: 8.8, color: GRAY });

  d.h1('7', 'Identification and labelling', false);
  d.para('Asset tags are applied at the factory before packing. Tag content is taken from the serial manifest or from a customer file referenced on the order.');
  d.tcap('Table 7-1   Identification selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['E1', 'Asset Tag Format', 'None, Numeric 8 Digit, Alphanumeric 10 Character, Customer Prefix and 6 Digits, Code 128 Barcode Label, QR Label with Serial'],
    ['E2', 'Asset Tag Placement', 'Top Cover, Rear Panel, Front Bezel, Inside Side Panel'],
    ['E3', 'Firmware Setup Password', 'Not Set, Vendor Default, Customer Supplied'],
  ]);

  d.h1('8', 'Service cover', false);
  d.para('Service cover is quoted per machine and starts on the date of delivery. The service region is taken from the delivery address unless a different region is stated on the order, which is normal for machines that are shipped to a staging site and deployed elsewhere.');
  d.tcap('Table 8-1   Service selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['F1', 'Warranty Tier', 'Base 12 Months, Extended 36 Months, Extended 60 Months, Extended 60 Months with Accidental Damage'],
    ['F2', 'Service Response Level', 'Next Business Day Remote, Next Business Day On Site, Four Hour On Site, Two Hour On Site with Spares Locker'],
    ['F3', 'Service Region', 'See Table 8-2'],
  ]);
  d.tcap('Table 8-2   Service Region values');
  d.table([60, 180, 60, 180], ['Code', 'Value', 'Code', 'Value'], pairRows(REGIONS), { size: 8.4 });

  d.h1('9', 'Packaging and delivery', false);
  d.tcap('Table 9-1   Packaging and delivery selections');
  d.table([54, 150, 278], ['Ref.', 'Selection', 'Values'], [
    ['G1', 'Packaging Type', 'Standard Carton, Recycled Carton, Reusable Crate, Bulk Pallet Pack, Individual Retail Box'],
    ['G2', 'Shipping Method', 'Standard Ground, Express Air, Palletised Freight, Customer Collection'],
    ['G3', 'Delivery Documentation Set', 'Standard Packing List, Packing List with Serial Manifest, Full Compliance Dossier'],
    ['G4', 'Installation Service', 'None, Desk Side Setup, Full Deployment with Data Transfer, Rack Install and Cable Dressing'],
  ]);
  d.para('Reusable crates are collected on the next scheduled delivery to the same address. Bulk Pallet Pack holds eight towers per pallet with peripherals packed separately and is intended for staging sites.', { size: 8.8, color: GRAY });

  d.h1('10', 'Availability notes', false);
  d.para('The selections in this section are otherwise free of one another. The notes below are the only restrictions that apply, and the order desk applies them at the time of quotation.');
  d.reqs([
    ['Note 1', 'The Standard Ears and the Extended Ears with Cable Arm rack ear kits can be ordered only with the Rack Chassis 4U chassis form.'],
    ['Note 2', 'Locking Castors and Heavy Duty Castors cannot be ordered with the Rack Chassis 4U chassis form.'],
    ['Note 3', 'The Tempered Glass side panel is not available with the Rack Chassis 4U chassis form.'],
    ['Note 4', 'The Rack Install and Cable Dressing installation service can be ordered only with the Rack Chassis 4U chassis form.'],
    ['Note 5', 'Four Hour On Site and Two Hour On Site with Spares Locker are not offered in the Southeast Europe, Turkey and Caucasus, or Australia and New Zealand service regions.'],
    ['Note 6', 'Two Hour On Site with Spares Locker can be ordered only together with the Extended 60 Months or the Extended 60 Months with Accidental Damage warranty tier.'],
    ['Note 7', 'Bulk Pallet Pack packaging can be ordered only with the Palletised Freight shipping method.'],
    ['Note 8', 'The Full Deployment with Data Transfer installation service cannot be ordered with the No Operating System image.'],
  ]);

  d.h1('11', 'Lead times and revision history', false);
  d.para('The values held in stock in Delft ship within the quoted lead time. Finishes other than Graphite Matte, keyboard layouts outside the four European layouts held in Delft, and any customer artwork or policy file add to the quoted lead time as set out below.');
  d.tcap('Table 11-1   Lead time additions');
  d.table([300, 182], ['Selection made', 'Addition to quoted lead time'], [
    ['Any chassis finish other than Graphite Matte', '5 working days'],
    ['Copper Bronze finish', '15 working days'],
    ['Keyboard layout outside KB-1201, KB-1202, KB-1203 and KB-1205', '5 working days'],
    ['Customer Logo Plate', '10 working days'],
    ['Customer Supplied Policy File', '3 working days'],
    ['Reusable Crate packaging', '5 working days'],
  ]);
  d.tcap('Table 11-2   Revision history');
  d.table([46, 70, 366], ['Rev', 'Date', 'Change'], [
    ['A', '2025-09-08', 'First issue for the VANTIS 1000 platform.'],
    ['B', '2025-12-15', 'Interface language list extended to twenty values. Time zone selection added.'],
    ['C', '2026-02-11', 'Service region list extended to fifteen values. Note 5 added. Code SR-1609 corrected from SR-1690.'],
    ['D', '2026-07-20', 'Keyboard layout list extended to twenty-eight values. Feet and Base selection added. Notes 6 to 8 added. Withdrawn: KB-1229 (Ukrainian), not reissued.'],
  ]);
  d.para('Questions on this section are handled by the order desk. Technical questions on the platforms themselves are handled by the addresses printed in Section 1.', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

let doc = build([]);
doc = build(doc.toc);
write(doc, 'b1_KS-OG-1000-02_ordering_guide_options.pdf');
