'use strict';

const { Doc, GRAY } = require('./pdf-engine.js');
const { customerHead, write } = require('./common.js');

function build(tocEntries) {
  const d = new Doc({
    company: 'Corveth Group Services Ltd',
    docId: 'CG-TD-2027-046',
    rev: 'A',
    footerLeft: 'Corveth Group  |  Annex B to tender CG-TD-2027-046  |  Commercial in confidence',
  });

  customerHead(d, 'Tender Annex B', 'Procurement, Reading');
  d.para('Instrumentation Workstation Clusters', { size: 15.5, bold: true, after: 2 });
  d.para('Technical requirements for the supply of 96 clusters to the Brentmoor Park test halls', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Tender no.', 'CG-TD-2027-046'],
    ['Annex', 'B, technical requirements'],
    ['Revision', 'A'],
    ['Date', '2026-08-28'],
    ['Quantity', '96 clusters, delivered in three lots'],
    ['Basis of catalogue', 'Kelvara VANTIS 6800 range, catalogue issue 2026-2'],
    ['Issued by', 'Procurement, Corveth Group Services Ltd'],
    ['Return by', '2026-09-25, 12:00 local time'],
  ]);

  d.h2('Contents');
  d.tocBlock(tocEntries.length ? tocEntries : [{ label: 'placeholder', page: 1 }]);

  d.h1('1', 'Scope of this annex', false);
  d.para('This annex states the technical requirements for the instrumentation workstation clusters described in the tender. It is written against the supplier catalogue named above, because the test halls are already fitted out with that range and the spares holding is built around it. Alternative ranges are dealt with in Annex D and are not covered here.');
  d.para('Commercial terms, delivery lots, packaging and the pricing schedule are in Annex A. Where a figure in this annex differs from a figure in Annex A, this annex is the technical statement and Annex A is the commercial one; a difference between them is raised with the buyer named in Section 13 rather than resolved by the tenderer.');

  d.h1('2', 'What a cluster is', false);
  d.para('A cluster is the equipment at one instrumentation station in a test hall. It is made up of towers, displays, drives and cards, all carried by a single standby supply. The counts below are the counts that a cluster is quoted and priced at.');
  d.tcap('Table 2-1   Composition of a cluster');
  d.table([140, 90, 252], ['Item', 'Count', 'Note'], [
    ['Tower', 'One or two', 'Two towers where the station runs the acquisition and the analysis side by side.'],
    ['Display', 'One to three', 'Three displays at every station in halls 2 and 3.'],
    ['Internal drive', 'One to four per tower', 'Counted per tower, not per cluster.'],
    ['Expansion card', 'As needed, within the slots of the tower', 'Counted per tower.'],
    ['Rear panel module', 'At most one per tower', 'See Section 6.'],
    ['Standby supply', 'One per cluster', 'Carries every tower and every display in the cluster.'],
  ]);
  d.para('Where a cluster has two towers, the two towers do not have to be the same model and do not have to carry the same cards or the same number of drives. Each tower is specified in its own right.');

  d.h1('3', 'Towers', false);
  d.para('Three tower bodies are in the range. The drive bay count and the board slot count are the two figures that decide how much can be fitted in a tower, and they differ between the three bodies.');
  const f1 = d.fnRef();
  d.ensure(150);
  d.fn(f1, 'Draw figures throughout this annex are the figures in the supplier catalogue, measured at 230 V and at the sustained load of the part. They do not include the start-up surge.');
  d.tcap('Table 3-1   Tower bodies');
  d.table([120, 96, 84, 84, 98], ['Tower', 'Base draw ' + f1, 'Drive bays', 'Board slots', 'Longest card'], [
    ['TW-6810 Standard', '75 W', '4', '4', '280 mm'],
    ['TW-6820 Compact', '60 W', '3', '3', '200 mm'],
    ['TW-6830 Extended', '95 W', '6', '7', '340 mm'],
  ]);
  d.para('The base draw covers the body, the board, the fans and the front panel. The processor, the cards and the drives are added to it in Section 9.');

  const f2 = d.fnRef();
  d.ensure(160);
  d.fn(f2, 'A tower fitted with the redundant supply module RS-6710 has one fewer board slot available for cards, and its draw is 15 W higher than the figure calculated in Section 9.1.');
  d.tcap('Table 3-2   Tower options');
  d.table([120, 100, 262], ['Code', 'Option', 'Description'], [
    ['RS-6710 ' + f2, 'Redundant supply module', 'Second supply unit in the same body, hot swappable from the rear.'],
    ['FF-6720', 'Front dust filter', 'Washable, fitted behind the front bezel. Required in halls 2 and 3.'],
    ['CL-6730', 'Chassis lock', 'Keyed, common key across the site.'],
    ['RK-6740', 'Rack conversion kit', 'Converts the body for a 19 inch rack. Not used at this site.'],
  ]);
  d.para('The redundant supply module is required on the acquisition tower of every cluster in hall 3, where a supply failure during a run costs the whole run. It is not required elsewhere and is priced as an option in Annex A.');

  d.h1('4', 'Processors', false);
  d.para('Three processors are in the range and any of them can be fitted in any of the three bodies.');
  d.tcap('Table 4-1   Processors');
  d.table([120, 100, 262], ['Processor', 'Draw', 'Note'], [
    ['CP-6310', '85 W', 'Acquisition towers.'],
    ['CP-6330', '135 W', 'Analysis towers.'],
    ['CP-6350', '190 W', 'Offered for the analysis towers of hall 3 only.'],
  ]);

  d.h1('5', 'Expansion cards and slots', false);
  d.para('Cards are fitted in the board slots of a tower. Most cards take one slot; the wide graphics card takes two adjacent slots. The total number of slots taken by the cards in a tower cannot be more than the slot count of that tower body.');
  d.tcap('Table 5-1   Expansion cards');
  d.table([104, 74, 72, 84, 148], ['Card', 'Slots', 'Draw', 'Length', 'Note'], [
    ['CD-6410', '1', '120 W', '240 mm', 'Graphics, standard.'],
    ['CD-6420', '2', '260 W', '280 mm', 'Graphics, wide. Two adjacent slots.'],
    ['CD-6430', '1', '25 W', '180 mm', 'Capture card. Up to two per tower.'],
    ['CD-6440', '1', '15 W', '170 mm', 'Storage controller.'],
    ['CD-6450', '1', '20 W', '190 mm', 'Four port network card.'],
  ]);
  d.para('Every tower carries at least one graphics card, either the standard or the wide one, because the displays are driven from it. A tower does not carry two graphics cards. The capture card is the only card of which a tower may carry two.');

  d.h1('6', 'Rear panel modules', false);
  d.para('The rear panel of every tower body has one cut-out for an interface module. Twelve modules are in the range and a tower is fitted with at most one of them. A tower with no module keeps the blanking plate that comes with the body.');
  d.tcap('Table 6-1   Rear panel modules');
  d.table([56, 185, 56, 185], ['Code', 'Module', 'Code', 'Module'], [
    ['PM-6011', 'Serial, two port', 'PM-6017', 'Coaxial bulkhead'],
    ['PM-6012', 'Serial, four port', 'PM-6018', 'Instrument bus interface'],
    ['PM-6013', 'Parallel port', 'PM-6019', 'Vehicle bus interface'],
    ['PM-6014', 'Card reader', 'PM-6020', 'Timecode input'],
    ['PM-6015', 'Audio breakout', 'PM-6021', 'Optical isolator'],
    ['PM-6016', 'Fibre bulkhead', 'PM-6022', 'Sensor terminal block'],
  ]);
  d.para('The modules draw their power from the board and no draw figure is carried for them in the sizing of Section 9.');

  d.h1('7', 'Drives and bays', false);
  d.para('Every tower in the range takes up to four internal drives, and the clusters in this tender are quoted with four drives in each tower. Drives are fitted in the drive bays of the body, one drive to a bay.');
  d.tcap('Table 7-1   Drives');
  d.table([120, 100, 262], ['Drive', 'Draw each', 'Note'], [
    ['DR-6510', '9 W', 'Spinning, 3.5 inch. Bulk capture storage.'],
    ['DR-6530', '6 W', 'Solid state, 2.5 inch.'],
    ['DR-6550', '11 W', 'High speed module. Used for the capture buffer.'],
  ]);
  d.para('The high speed modules and the spinning drives cannot be fitted in the same tower: the vibration of the spinning drives is enough to raise the error rate of the modules. Solid state drives can be fitted alongside either of the other two types.');
  const f3 = d.fnRef();
  d.ensure(90);
  d.fn(f3, 'Drive trays are supplied with every bay, whether or not a drive is fitted in it, and are not priced separately.');
  d.para('Each tower carries at least one drive, which holds the operating system and the acquisition software. ' + f3 + ' A cluster with two towers therefore carries at least two drives.');

  d.h1('8', 'Displays', false);
  d.para('Three displays are in the range. A cluster carries one, two or three of them, and they do not have to be the same model within a cluster.');
  d.tcap('Table 8-1   Displays');
  d.table([120, 100, 262], ['Display', 'Draw', 'Note'], [
    ['MN-6610', '22 W', '24 inch. Fitted as the third display where one is used for the log window.'],
    ['MN-6630', '30 W', '27 inch. Standard fit in halls 2 and 3.'],
    ['MN-6650', '46 W', '32 inch.'],
  ]);
  d.para('Displays are carried by the standby supply of the cluster and are counted in the load calculation of Section 9.2 whichever tower they are connected to.');

  d.h1('9', 'Load and the standby supply', false);
  d.h2('9.1  Draw of one tower');
  d.para('The draw of a tower is the sum of the base draw of its body, the draw of its processor, the draw of each card fitted in it, and the draw of each drive fitted in it. Cards and drives are counted once each, so a tower with two capture cards counts the capture card draw twice.');
  d.h2('9.2  Load on the standby supply');
  d.para('The load on the standby supply of a cluster is the sum of the draw of every tower in the cluster and the draw of every display in the cluster. The combined load must not exceed 80 per cent of the output rating of the standby supply, which leaves the reserve the site standard requires for the transfer to battery.');
  d.tcap('Table 9-1   Standby supplies');
  d.table([120, 110, 252], ['Standby supply', 'Output rating', 'Note'], [
    ['UP-6910', '1500 W', 'Rack mounted, two units per hall bay.'],
    ['UP-6930', '2200 W', 'Rack mounted.'],
    ['UP-6950', '3000 W', 'Floor standing. Needs 400 mm of clear floor beside the bay.'],
  ]);
  d.para('One standby supply carries one cluster. A supply is never shared between clusters, even where two clusters stand in the same hall bay and the combined load would fit inside one supply.');

  d.h1('10', 'Cards and the chassis', false);
  d.para('A card has to fit the body it is fitted in, measured from the slot bracket to the far end of the card. Cards of up to 280 mm are accepted in the TW-6810 standard chassis. Cards of 280 mm or more require the TW-6830 extended chassis. The TW-6820 compact chassis accepts cards of up to 200 mm.');
  d.para('The lengths of the five cards are in Table 5-1 and the longest card each body accepts is in Table 3-1.');

  d.h1('11', 'Requirements', false);
  d.para('The requirements below apply to every cluster supplied under this tender.');
  d.reqs([
    ['B-201', 'A cluster is made up of one or two towers, one to three displays and one standby supply.'],
    ['B-202', 'Each tower carries one processor, at least one drive and at least one graphics card.'],
    ['B-203', 'A tower carries one graphics card only, either CD-6410 or CD-6420.'],
    ['B-204', 'A tower may carry up to two capture cards CD-6430. Every other card is fitted at most once per tower.'],
    ['B-205', 'The number of drives in a tower must not exceed the drive bay count of its body.'],
    ['B-206', 'The total number of slots taken by the cards in a tower must not exceed the board slot count of its body.'],
    ['B-207', 'High speed modules DR-6550 and spinning drives DR-6510 must not be fitted in the same tower.'],
    ['B-208', 'A tower is fitted with at most one of the twelve rear panel modules in Table 6-1.'],
    ['B-209', 'Every card fitted in a tower must be within the longest card length that the body accepts.'],
    ['B-210', 'The draw of a tower is the sum of its base draw, its processor draw, the draw of each of its cards and the draw of each of its drives.'],
    ['B-211', 'The load on the standby supply is the sum of the draw of every tower and every display in the cluster.'],
    ['B-212', 'The load on the standby supply must not exceed 80 per cent of its output rating.'],
    ['B-213', 'The acquisition tower of every cluster in hall 3 is fitted with the redundant supply module RS-6710.'],
    ['B-214', 'Every tower in halls 2 and 3 is fitted with the front dust filter FF-6720.'],
  ]);

  d.h1('12', 'Indicative cluster', false);
  d.para('The cluster below is the one used to price the bulk of hall 2 and is given so that the tenderer can see how the figures in this annex are meant to be added up. It is indicative: the schedule in Annex A carries the counts that are actually being bought.');
  d.tcap('Table 12-1   Indicative hall 2 cluster');
  d.table([140, 171, 171], ['Item', 'Acquisition tower', 'Analysis tower'], [
    ['Body', 'TW-6810 Standard, 75 W', 'TW-6810 Standard, 75 W'],
    ['Processor', 'CP-6330, 135 W', 'CP-6330, 135 W'],
    ['Graphics card', 'CD-6410, 120 W, one slot', 'CD-6410, 120 W, one slot'],
    ['Other cards', 'CD-6450, 20 W, one slot', 'CD-6450, 20 W, one slot'],
    ['Slots taken', '2 of 4', '2 of 4'],
    ['Drives', '2 x DR-6530, 12 W', '2 x DR-6530, 12 W'],
    ['Bays taken', '2 of 4', '2 of 4'],
    ['Rear panel module', 'PM-6020 Timecode input', 'None'],
    ['Draw of the tower', '362 W', '362 W'],
  ]);
  d.kv([
    ['Displays', '3 x MN-6630, 90 W'],
    ['Load on the standby supply', '362 + 362 + 90 = 814 W'],
    ['Standby supply', 'UP-6910, 1500 W'],
    ['Reserve check', '80 per cent of 1500 W is 1200 W, which is above the 814 W load'],
  ], 160);

  d.h1('13', 'Test hall environment', false);
  d.para('The equipment stands in working test halls and not in a machine room. The conditions below are the conditions it has to run in, and they are the reason for the dust filter of Section 3 and for the vibration restriction of Section 7.');
  d.tcap('Table 13-1   Conditions in the halls');
  d.table([130, 110, 122, 120], ['Condition', 'Hall 1', 'Halls 2 and 3', 'Note'], [
    ['Air temperature', '18 to 26 \u00b0C', '15 to 32 \u00b0C', 'Halls 2 and 3 have roller doors at both ends.'],
    ['Relative humidity', '30 to 60 per cent', '20 to 70 per cent', 'Not controlled in halls 2 and 3.'],
    ['Airborne dust', 'Low', 'Brake and tyre dust', 'Filters washed weekly by the hall team.'],
    ['Floor vibration', 'Low', 'Continuous during a run', 'Rigs run on the same slab as the stations.'],
  ]);
  d.para('The stations in halls 2 and 3 sit in a bay at the end of the hall, three metres from the nearest rig, on the same slab. They are not isolated from the slab and there is no plan to isolate them.');

  d.h1('14', 'Labelling and asset records', false);
  d.para('Every tower, display and standby supply is labelled before it leaves the supplier and is listed in the delivery record against the cluster it belongs to. The label carries the site asset number, which the buyer issues to the supplier two weeks before each lot is delivered.');
  const f4 = d.fnRef();
  d.ensure(120);
  d.fn(f4, 'Asset numbers are issued by the buyer in blocks of fifty and are not sequential across lots.');
  d.tcap('Table 14-1   Labelling');
  d.table([120, 130, 232], ['Item', 'Label position', 'Content'], [
    ['Tower', 'Rear panel, above the cut-out', 'Asset number ' + f4 + ', cluster number, hall and bay'],
    ['Display', 'Rear, below the stand mount', 'Asset number, cluster number'],
    ['Standby supply', 'Front bezel, right side', 'Asset number, cluster number, date of the battery'],
    ['Rear panel module', 'None', 'Recorded in the delivery record only'],
  ]);
  d.para('The delivery record is a spreadsheet in the format issued with the tender documents. One row per item, one file per lot.');

  d.h1('15', 'Spares holding and lots', false);
  d.para('The clusters are delivered in three lots, one per hall, and each lot is accompanied by the spares holding below. The spares are held by the hall team in the bay cabinet and are replenished against use, not on a schedule.');
  d.tcap('Table 15-1   Lots');
  d.table([90, 130, 120, 142], ['Lot', 'Hall', 'Clusters', 'Delivery week'], [
    ['1', 'Hall 1', '24', '2027-01-11'],
    ['2', 'Hall 2', '40', '2027-02-08'],
    ['3', 'Hall 3', '32', '2027-03-08'],
  ]);
  d.tcap('Table 15-2   Spares held per lot');
  d.table([130, 90, 262], ['Item', 'Quantity', 'Note'], [
    ['Graphics card CD-6410', '2', ''],
    ['Network card CD-6450', '2', ''],
    ['Solid state drive DR-6530', '4', ''],
    ['High speed module DR-6550', '2', 'Hall 3 lot only.'],
    ['Front dust filter FF-6720', '10', 'Halls 2 and 3 lots only.'],
    ['Standby supply battery pack', '1', ''],
  ]);
  d.para('Spares are priced in Annex A and are delivered with the lot they belong to. A spare that is fitted in service keeps the asset number of the item it replaced, and the swap is recorded by the hall team.');

  d.h1('16', 'Administration', false);
  d.para('Questions on this annex are put in writing to the buyer named below and are answered to every tenderer at the same time. The answer is issued as a numbered clarification and forms part of the tender documents. Questions received after 2026-09-18 are not answered.');
  d.kv([
    ['Buyer', 'H. Aldridge, Procurement'],
    ['Address for questions', 'tenders@corveth.example, subject line CG-TD-2027-046'],
    ['Clarifications issued', 'None at the date of this annex'],
    ['Return address', 'As stated in the tender instructions, Annex A Section 2'],
  ], 150);
  d.tcap('Table 16-1   Revision history');
  d.table([46, 76, 360], ['Rev', 'Date', 'Change'], [
    ['A', '2026-08-28', 'First issue with the tender.'],
  ]);
  d.para('End of Annex B.', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

let doc = build([]);
doc = build(doc.toc);
write(doc, 'd5_CG-TD-2027-046_annex_b_cluster_requirements.pdf');
