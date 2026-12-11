'use strict';

const { Doc, GRAY } = require('./pdf-engine.js');
const { vendorHead, write } = require('./common.js');

function build(tocEntries) {
  const d = new Doc({
    company: 'Kelvara Systems B.V.',
    docId: 'KS-TQ-4600-03',
    rev: 'C',
    footerLeft: 'Thermal qualification note  |  Internal, controlled document',
  });

  vendorHead(d, 'Thermal Qualification Note', 'Thermal Engineering, Delft');
  d.para('VANTIS 4600 Cooling Qualification', { size: 15.5, bold: true, after: 2 });
  d.para('Thermal classes of the Aureus processor range and the cooling that each class carries', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Document no.', 'KS-TQ-4600-03'],
    ['Revision', 'C'],
    ['Released', '2026-05-28'],
    ['Platform', 'VANTIS 4600, all four chassis variants'],
    ['Owner', 'Thermal Engineering'],
    ['Supersedes', 'KS-TQ-4600-03 Rev B (2026-01-19)'],
  ]);

  d.h1('1', 'Purpose and scope', false);
  d.para('This note sets out how the cooling of a VANTIS 4600 follows from the fitted processor. It covers the rated thermal load of each processor in the Aureus range, the thermal class that the load falls into, and the coolers, chassis, fan counts, fan sizes and fan sets that each class carries. It applies to factory builds and to any field change of processor or cooler.');
  d.para('The rated thermal load and the thermal class are not ordered. They are properties of the fitted processor: the load is the figure released by Thermal Engineering for that processor, the class is the band the load falls into, and both are printed on the qualification label inside the side panel. Everything else in this note is ordered: the cooler, the chassis, the number of chassis fans, the fan size and the fan set.');

  d.h1('2', 'Rated thermal load', false);
  d.para('Eight processors are released on the platform. The rated thermal load is the sustained figure measured at the qualification conditions of Section 9 and is the only load figure used anywhere in the cooling design. It is not the peak figure quoted in the marketing datasheet and the two should not be compared.');
  d.tcap('Table 2-1   Aureus processor range and rated thermal load');
  d.table([96, 100, 82, 204], ['Processor', 'Rated thermal load', 'Cores', 'Notes'], [
    ['AR-4110', '65 W', '6', 'Entry build.'],
    ['AR-4120', '95 W', '8', ''],
    ['AR-4130', '105 W', '10', ''],
    ['AR-4150', '125 W', '12', ''],
    ['AR-4160', '150 W', '16', ''],
    ['AR-4170', '185 W', '20', ''],
    ['AR-4180', '205 W', '24', 'Wide package, taller retention frame.'],
    ['AR-4190', '250 W', '32', 'Wide package, taller retention frame.'],
  ]);

  d.h1('3', 'Thermal classes', false);
  d.para('The rated thermal load places the machine in one of four thermal classes. The bands are closed at both ends and leave no gap: every released load figure falls in exactly one class.');
  d.tcap('Table 3-1   Thermal class bands');
  d.table([84, 150, 248], ['Thermal class', 'Rated thermal load', 'Processors in this class'], [
    ['T1', 'Up to and including 95 W', 'AR-4110, AR-4120'],
    ['T2', '96 W to 125 W', 'AR-4130, AR-4150'],
    ['T3', '126 W to 185 W', 'AR-4160, AR-4170'],
    ['T4', '186 W and above', 'AR-4180, AR-4190'],
  ]);
  d.note('The class is what the rest of this note is written against. Where a processor is added to the range, it takes the cooling of the class its load falls into and this note is not reissued for it.');

  d.h1('4', 'Permitted coolers', false);
  d.para('Five coolers are released on the platform. Each thermal class permits a subset of them, listed in Table 4-2. A cooler that is not permitted for the class of the fitted processor cannot be built, whichever chassis is ordered.');
  d.tcap('Table 4-1   Cooler range');
  d.table([90, 140, 252], ['Cooler', 'Type', 'Fitting notes'], [
    ['CX-4210', 'Stock Fan', 'Ships with the processor, 60 mm stack height.'],
    ['CX-4230', 'Low Profile', '42 mm stack height.'],
    ['CX-4250', 'Tower Air', 'Single tower, 155 mm stack height.'],
    ['CX-4270', 'Dual Tower Air', '168 mm stack height, does not clear the Compact chassis side panel.'],
    ['CX-4290', 'Sealed Liquid 280', 'Needs the 280 mm radiator mount.'],
  ]);
  d.tcap('Table 4-2   Permitted coolers by thermal class');
  d.table([120, 90, 90, 90, 90], ['Cooler', 'T1', 'T2', 'T3', 'T4'], [
    ['CX-4210 Stock Fan', 'Yes', '-', '-', '-'],
    ['CX-4230 Low Profile', 'Yes', '-', '-', '-'],
    ['CX-4250 Tower Air', 'Yes', 'Yes', '-', '-'],
    ['CX-4270 Dual Tower Air', 'Yes', 'Yes', 'Yes', '-'],
    ['CX-4290 Sealed Liquid 280', 'Yes', 'Yes', 'Yes', 'Yes'],
  ]);

  d.h1('5', 'Chassis and airflow', false);
  d.para('Four chassis variants are released. Each one has a fixed number of chassis fan mounts and its own accepted fan sizes, and only two of them carry the 280 mm radiator mount.');
  d.tcap('Table 5-1   Chassis range');
  d.table([104, 74, 92, 100, 112], ['Chassis', 'Fan mounts', '280 mm mount', 'Accepted fan sizes', 'Notes'], [
    ['CH-4810 Compact', '4', 'No', '92 mm, 120 mm', 'Side panel clears 155 mm of cooler stack height.'],
    ['CH-4820 Standard', '8', 'Yes', '80, 92, 120, 140 mm', ''],
    ['CH-4830 Low Noise', '3', 'No', '80, 92, 120, 140 mm', 'Lined panels, 32 dB(A) target at the desk.'],
    ['CH-4840 Extended', '8', 'Yes', '80, 92, 120, 140 mm', 'Deep body, second drive cage.'],
  ]);
  d.para('The number of chassis fans is ordered as a figure between 2 and 8. It cannot exceed the fan mount count of the ordered chassis, and it cannot fall below the minimum for the thermal class given in Table 6-1. All chassis fans in a machine are the same size.');

  d.h1('6', 'Minimum fan count', false);
  d.para('The minimum number of chassis fans follows from the thermal class and not from the cooler. A machine in class T3 built with the sealed liquid cooler still carries four chassis fans, because the minimum is set by the heat that has to leave the case rather than by the way it leaves the processor.');
  d.tcap('Table 6-1   Minimum chassis fan count by thermal class');
  d.table([120, 120, 242], ['Thermal class', 'Minimum fans', 'Basis'], [
    ['T1', '2', 'Front intake and rear exhaust.'],
    ['T2', '3', 'Adds the second front intake.'],
    ['T3', '4', 'Adds the top exhaust.'],
    ['T4', '6', 'Adds the second top exhaust and the base intake.'],
  ]);

  d.h1('7', 'Fan sets and retention', false);
  d.para('Two fan sets are released. The Standard set FN-4410 is the general-purpose part. The High Static Pressure set FN-4420 carries the thicker blade needed to push air through a lined panel or a radiator, and it is not produced in the 80 mm size.');
  d.tcap('Table 7-1   Fan sets');
  d.table([104, 130, 248], ['Fan set', 'Order code', 'Available sizes'], [
    ['Standard', 'FN-4410', '80 mm, 92 mm, 120 mm, 140 mm'],
    ['High Static Pressure', 'FN-4420', '92 mm, 120 mm, 140 mm'],
  ]);
  d.para('Class T4 machines are built with the High Static Pressure set. Classes T1 to T3 take either set.');
  d.h2('7.1  Cooler retention bracket');
  d.para('The reinforced cooler retention bracket BK-4310 spreads the cooler load across the board stiffener. It is fitted to every machine in class T3 and class T4, and it is not fitted below class T3, where the standard retention frame carries the cooler on its own. The bracket is chosen by the class, not by the cooler: a class T3 machine with the Tower Air cooler carries the bracket, and a class T2 machine with the sealed liquid cooler does not.');

  d.h1('8', 'Where two limits conflict', false);
  d.para('Two of the limits in this note are written against different things and can point in opposite directions. The minimum fan count in Table 6-1 is set by the thermal class of the processor. The fan mount count in Table 5-1 is set by the ordered chassis. For the Low Noise chassis, which has three mounts, the two cannot both be met from class T3 upwards, where the minimum is four fans.');
  d.para('The thermal class minimum takes precedence. It is a safety limit and it is never reduced to fit a chassis. The consequence is that the Low Noise chassis CH-4830 is not offered for machines in class T3 or class T4, and an order that pairs them is refused rather than built with three fans.');
  d.note('The same precedence applies to any limit added to this note later: a chassis, panel or acoustic limit is never allowed to reduce a thermal class minimum. Where a new limit cannot be met, the combination is withdrawn.', { bold: false });

  d.h1('9', 'Consolidated restrictions', false);
  d.para('The list below is the full set of restrictions that the cooling design places on a VANTIS 4600 build.');
  d.reqs([
    ['T-01', 'The rated thermal load of a machine is the figure listed against its processor in Table 2-1.'],
    ['T-02', 'The thermal class of a machine is the band its rated thermal load falls into, as set out in Table 3-1.'],
    ['T-03', 'The cooler must be one of those permitted for the thermal class in Table 4-2.'],
    ['T-04', 'The number of chassis fans is a figure between 2 and 8.'],
    ['T-05', 'The number of chassis fans must be at least the minimum for the thermal class in Table 6-1.'],
    ['T-06', 'The number of chassis fans must not exceed the fan mount count of the ordered chassis in Table 5-1.'],
    ['T-07', 'In the Compact chassis CH-4810 the fan size is restricted to 92 mm and 120 mm. The other three chassis accept all four sizes.'],
    ['T-08', 'The High Static Pressure fan set FN-4420 is not produced in the 80 mm size and cannot be ordered with it.'],
    ['T-09', 'Machines in class T4 are built with the High Static Pressure fan set FN-4420.'],
    ['T-10', 'Machines in class T3 and class T4 are built with the reinforced cooler retention bracket BK-4310. Machines in class T1 and class T2 are built without it.'],
    ['T-11', 'The sealed liquid cooler CX-4290 requires a chassis with the 280 mm radiator mount, which is CH-4820 or CH-4840.'],
    ['T-12', 'The dual tower cooler CX-4270 does not clear the Compact chassis CH-4810 and cannot be ordered with it.'],
    ['T-13', 'The Low Noise chassis CH-4830 is not offered for machines in class T3 or class T4, in accordance with the precedence stated in Section 8.'],
  ]);

  d.h1('10', 'Qualification conditions', false);
  d.para('Rated thermal loads and fan counts in this note hold at an inlet air temperature of 25 °C at sea level, with the machine standing on a hard surface with 50 mm of clearance behind it and the side panels closed. Sites above 2000 m, inlet temperatures above 30 °C and rack installations behind a closed door are outside these conditions and are handled as a project by Thermal Engineering.');
  d.tcap('Table 10-1   Revision history');
  d.table([46, 76, 360], ['Rev', 'Date', 'Change'], [
    ['A', '2025-10-02', 'First issue, six processors, three chassis, classes T1 to T3.'],
    ['B', '2026-01-19', 'AR-4180 added, class T4 introduced, CH-4840 added.'],
    ['C', '2026-05-28', 'AR-4190 added. Fan mount count of CH-4830 corrected from four to three, and the precedence of Section 8 stated. High Static Pressure set withdrawn in 80 mm.'],
  ]);
  d.para('Queries on this note: thermal.engineering@kelvara-systems.example', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

write(build([]), 'd3_KS-TQ-4600-03_cooling_qualification.pdf');
