'use strict';

const { Doc, GRAY } = require('./pdf-engine.js');
const { vendorHead, write } = require('./common.js');

function build() {
  const d = new Doc({
    company: 'Kelvara Systems B.V.',
    docId: 'KS-OG-2200-01',
    rev: 'B',
    footerLeft: 'Ordering guide  |  Prices and codes subject to change without notice',
  });

  vendorHead(d, 'Ordering Guide', 'Section 1 of 3');
  d.para('VANTIS 2200 Desk Workstation', { size: 16, bold: true, after: 2 });
  d.para('Platform build selections and the combinations that can be ordered', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Document no.', 'KS-OG-2200-01'],
    ['Revision', 'B'],
    ['Issue date', '2026-06-30'],
    ['Applies to', 'VANTIS 2200 orders placed from 2026-07-01'],
    ['Issued by', 'Product Marketing, Delft'],
  ]);

  d.h1('1', 'Platform', false);
  d.para('The VANTIS 2200 is a single desk workstation platform built in three chassis sizes on a common board family. Every machine is built to order from the six lines in Table 1-1, plus at most one rear accessory bracket. There is no default build: an order states one value for each of the six lines.');
  d.tcap('Table 1-1   Build selections');
  d.table([54, 122, 306], ['Ref.', 'Selection', 'Values'], [
    ['1', 'Chassis Size', 'Mini (CH-2110), Midi (CH-2130), Full (CH-2150)'],
    ['2', 'Board Tier', 'Essential (BD-2210), Professional (BD-2230), Elite (BD-2250)'],
    ['3', 'Processor', 'Corvin 3 (CP-2310), Corvin 5 (CP-2330), Corvin 7 (CP-2350), Corvin 9 (CP-2370)'],
    ['4', 'Cooler', 'Stock Fan (CL-2410), Tower Air (CL-2430), Sealed Liquid 240 (CL-2450)'],
    ['5', 'Panel Finish', 'Graphite (PF-2510), Pearl (PF-2530), Deep Blue (PF-2550)'],
    ['6', 'Warranty Tier', '12 Months (SV-2610), 36 Months (SV-2630), 60 Months (SV-2650)'],
  ]);
  d.para('The tables in Sections 2 to 5 give every combination that can be ordered. A combination marked with a dash cannot be built and is refused at order entry.');

  d.h1('2', 'Chassis size and board tier', false);
  d.para('The Elite board carries the wide power stage and the additional slot row, and fits only the Full chassis. The Essential board is built for the two smaller chassis and is not offered in the Full chassis, where the Professional board is the entry choice.');
  d.tcap('Table 2-1   Board tier against chassis size');
  d.table([160, 108, 108, 108], ['Board tier', 'Mini', 'Midi', 'Full'], [
    ['Essential (BD-2210)', 'Yes', 'Yes', '-'],
    ['Professional (BD-2230)', 'Yes', 'Yes', 'Yes'],
    ['Elite (BD-2250)', '-', '-', 'Yes'],
  ]);

  d.h1('3', 'Processor and board tier', false);
  d.para('The processor is fitted at the factory and is not a field upgrade. The Corvin 7 needs the heavier power stage of the Professional board or better; the Corvin 9 is offered on the Elite board only.');
  d.tcap('Table 3-1   Processor against board tier');
  d.table([148, 112, 112, 112], ['Processor', 'Essential', 'Professional', 'Elite'], [
    ['Corvin 3 (CP-2310)', 'Yes', 'Yes', 'Yes'],
    ['Corvin 5 (CP-2330)', 'Yes', 'Yes', 'Yes'],
    ['Corvin 7 (CP-2350)', '-', 'Yes', 'Yes'],
    ['Corvin 9 (CP-2370)', '-', '-', 'Yes'],
  ]);

  d.h1('4', 'Cooling', false);
  d.para('The Sealed Liquid 240 cooler needs the 240 mm radiator mount, which the Mini chassis does not have. The Corvin 9 is released with the sealed liquid cooler only, and the Corvin 7 is not released with the stock fan.');
  d.tcap('Table 4-1   Cooler against chassis size');
  d.table([172, 102, 102, 102], ['Cooler', 'Mini', 'Midi', 'Full'], [
    ['Stock Fan (CL-2410)', 'Yes', 'Yes', 'Yes'],
    ['Tower Air (CL-2430)', 'Yes', 'Yes', 'Yes'],
    ['Sealed Liquid 240 (CL-2450)', '-', 'Yes', 'Yes'],
  ]);
  d.tcap('Table 4-2   Cooler against processor');
  d.table([148, 84, 84, 84, 84], ['Cooler', 'Corvin 3', 'Corvin 5', 'Corvin 7', 'Corvin 9'], [
    ['Stock Fan (CL-2410)', 'Yes', 'Yes', '-', '-'],
    ['Tower Air (CL-2430)', 'Yes', 'Yes', 'Yes', '-'],
    ['Sealed Liquid 240 (CL-2450)', 'Yes', 'Yes', 'Yes', 'Yes'],
  ]);

  d.h1('5', 'Finish and cover', false);
  d.para('The Deep Blue panel set is pressed for the two larger chassis only and cannot be ordered on the Mini chassis. Graphite and Pearl are available on all three chassis sizes.');
  d.para('Cover of 60 months is offered from the Corvin 5 upwards. Machines built with the Corvin 3 take 12 or 36 months.');
  d.tcap('Table 5-1   Finish and cover restrictions');
  d.table([170, 312], ['Selection', 'Restriction'], [
    ['Deep Blue (PF-2550)', 'Not available with the Mini chassis.'],
    ['60 Months (SV-2650)', 'Not available with the Corvin 3 processor.'],
  ]);

  d.h1('6', 'Rear accessory slot', false);
  d.para('Every VANTIS 2200 chassis has one rear accessory slot behind the port cluster. One bracket from Table 6-1 can be fitted in it, and the slot cannot be shared: an order carries at most one of the four brackets. An order that omits all four is built with the blanking plate that comes with the chassis.');
  d.tcap('Table 6-1   Rear accessory brackets');
  d.table([92, 170, 220], ['Code', 'Bracket', 'Notes'], [
    ['AC-2710', 'Media Card Reader', 'Reads the two card formats listed in Section 3 of the accessory guide.'],
    ['AC-2730', 'Serial Port Bracket', 'One nine-pin port on a bracket-mounted header cable.'],
    ['AC-2750', 'Second Network Port', 'Copper, shares the on-board controller.'],
    ['AC-2770', 'Fibre Bulkhead', 'Requires the Elite board, which carries the optical header.'],
  ]);
  d.note('The rear accessory slot is not a card slot. Expansion cards are ordered against the slot rows of the board and are covered in Section 2 of this guide.');

  d.h1('7', 'Worked order', false);
  d.para('A machine for the design office, quoted in June 2026:');
  d.kv([
    ['Chassis Size', 'Full (CH-2150)'],
    ['Board Tier', 'Elite (BD-2250)'],
    ['Processor', 'Corvin 9 (CP-2370)'],
    ['Cooler', 'Sealed Liquid 240 (CL-2450)'],
    ['Panel Finish', 'Pearl (PF-2530)'],
    ['Warranty Tier', '60 Months (SV-2650)'],
    ['Rear accessory', 'Fibre Bulkhead (AC-2770)'],
  ], 130);
  d.para('Questions on combinations that are not shown in this section are handled by the order desk before the order is entered.', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

write(build(), 'd1_KS-OG-2200-01_platform_build_selections.pdf');
