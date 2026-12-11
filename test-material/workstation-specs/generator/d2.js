'use strict';

const { Doc, GRAY } = require('./pdf-engine.js');
const { vendorHead, write } = require('./common.js');

function build() {
  const d = new Doc({
    company: 'Kelvara Systems B.V.',
    docId: 'KS-EB-3400-07',
    rev: 'A',
    footerLeft: 'Platform Engineering  |  Internal and channel partners',
  });

  vendorHead(d, 'Engineering Bulletin', 'Platform Engineering, Delft');
  d.para('VANTIS 3400 Processor, Board and Memory Interoperability', { size: 15.5, bold: true, after: 2 });
  d.para('Released fit combinations for the Trellis processor range', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Bulletin no.', 'KS-EB-3400-07'],
    ['Revision', 'A'],
    ['Released', '2026-08-12'],
    ['Platform', 'VANTIS 3400 (all chassis variants)'],
    ['Supersedes', 'KS-EB-3400-06 in respect of memory capacity only'],
    ['Distribution', 'Order desk, field service, channel partners, catalogue data owners'],
  ]);

  d.h1('1', 'Purpose', false);
  d.para('This bulletin states the released fit combinations for the VANTIS 3400 platform following the addition of the two 24-core processors and the 256 GB memory capacity. It replaces the memory section of the previous bulletin in full. Everything else in KS-EB-3400-06 remains in force.');
  d.para('The platform is ordered as a processor, a board, a memory capacity, a memory kit type, a fan kit, a power supply and a chassis. The socket is not ordered: it follows from the processor, and the board must carry the same socket. Section 2 gives the processor list with its socket, and Section 3 gives the boards.');

  d.h2('1.1  Background');
  d.para('The Trellis range was released in two waves. The first wave, the four processors up to the TR-3460, was built around a single memory kit and a single fan kit, and the platform carried almost no restrictions beyond the socket. The second wave adds two processors with a substantially higher rated power and a memory bank that reaches 256 GB, and both of those changes bring restrictions that the order desk and the published catalogue have to carry.');
  d.para('Two further changes reached the platform at the same time and are covered here so that only one bulletin has to be read. The 850 W supply moved to the long body, which took it out of the Compact chassis, and the High Airflow fan kit was given the deeper hub, which had the same effect. Neither change was made for the new processors; both were made to bring the parts in line with the 5000 series, and both are permanent.');

  d.h1('2', 'Processor range', false);
  d.para('Six processors are released on the platform. Each one is built for one socket only, and the socket cannot be changed in the field because the retention frame is riveted to the board.');
  d.tcap('Table 2-1   Trellis processor range');
  d.table([96, 82, 68, 82, 154], ['Processor', 'Socket', 'Cores', 'Rated power', 'Notes'], [
    ['TR-3410', 'LX-820', '4', '65 W', 'Entry office build.'],
    ['TR-3420', 'LX-820', '6', '95 W', ''],
    ['TR-3440', 'LX-820', '8', '105 W', 'Highest core count on LX-820.'],
    ['TR-3460', 'LX-960', '12', '125 W', 'Entry point of the LX-960 socket.'],
    ['TR-3480', 'LX-960', '16', '165 W', ''],
    ['TR-3490', 'LX-960', '24', '205 W', 'Added in this revision.'],
  ]);
  d.note('The socket printed on the packing label is the socket of the fitted processor. Field replacement of a processor is limited to another processor of the same socket.');

  d.h1('3', 'Boards', false);
  d.para('Four boards are released. The socket column decides which processors a board accepts, and the maximum capacity column is a hard limit set by the memory controller trace layout, not by the number of slots alone.');
  d.tcap('Table 3-1   Board range');
  d.table([84, 78, 78, 104, 138], ['Board', 'Socket', 'Memory slots', 'Maximum memory', 'Slot rows'], [
    ['BM-3610', 'LX-820', '2', '64 GB', '2 short, 1 long'],
    ['BM-3630', 'LX-820', '4', '128 GB', '2 short, 2 long'],
    ['BM-3650', 'LX-960', '4', '192 GB', '1 short, 3 long'],
    ['BM-3670', 'LX-960', '8', '256 GB', '4 long, 1 wide'],
  ]);
  d.para('The eight-slot board BM-3670 is released only with the two highest processors, TR-3480 and TR-3490. The memory controller of the TR-3460 does not drive the second bank of four slots.', { size: 8.8, color: GRAY });

  d.h1('4', 'Memory', false);
  d.para('Memory is ordered as a capacity in gigabytes and a kit type. The capacity runs from 8 GB to 256 GB and is ordered in multiples of 8 GB. An order that does not state a capacity is built with 32 GB.');
  d.para('Two kit types are released. The Unbuffered kit is the standard part. The Registered kit carries the buffered modules needed above 128 GB and is electrically supported on the LX-960 boards only; it is not offered below 64 GB, where its latency penalty is not offset by any capacity gain.');
  d.tcap('Table 4-1   Memory kit types');
  d.table([104, 130, 248], ['Kit type', 'Order code', 'Released range'], [
    ['Unbuffered', 'MK-3510', '8 GB to 128 GB'],
    ['Registered', 'MK-3530', '64 GB to 256 GB, LX-960 boards only'],
  ]);
  d.para('Above 128 GB the Registered kit is mandatory. Between 64 GB and 128 GB inclusive either kit type can be ordered, subject to the board carrying the LX-960 socket in the case of the Registered kit.');
  d.h2('4.1  Cooling of the memory bank');
  d.para('At 192 GB and above the memory bank sits inside the processor airflow path and the High Airflow fan kit FK-3930 is required. Below 192 GB the Standard fan kit FK-3910 is sufficient for every released processor.');

  d.h2('4.2  Qualified modules');
  d.para('The ordered capacity is made up at the factory from the qualified modules below. The module mix is not a customer selection and is not printed on the order acknowledgement; it is recorded in the build record held against the serial number.');
  d.tcap('Table 4-2   Qualified memory modules');
  d.table([88, 74, 88, 232], ['Module', 'Size', 'Kit type', 'Notes'], [
    ['MM-3521', '8 GB', 'Unbuffered', ''],
    ['MM-3522', '16 GB', 'Unbuffered', ''],
    ['MM-3523', '32 GB', 'Unbuffered', 'Highest unbuffered module.'],
    ['MM-3541', '16 GB', 'Registered', ''],
    ['MM-3542', '32 GB', 'Registered', ''],
    ['MM-3543', '64 GB', 'Registered', 'Two of these are needed to reach 256 GB together with the 32 GB modules.'],
  ]);
  d.para('Modules of the two kit types are never mixed in one machine. A machine that is upgraded from an Unbuffered build to a capacity above 128 GB has its full memory bank replaced.', { size: 8.8, color: GRAY });

  d.h1('5', 'Chassis, power and fan kits', false);
  d.para('Two chassis variants and three power supplies are released on the platform.');
  d.tcap('Table 5-1   Chassis and power supply range');
  d.table([104, 108, 270], ['Item', 'Order code', 'Description'], [
    ['Compact chassis', 'CH-3810', 'Two board mounting patterns only: BM-3610 and BM-3630.'],
    ['Standard chassis', 'CH-3830', 'All four boards. Required for any build on the LX-960 socket.'],
    ['450 W supply', 'PS-3710', 'Single rail, short body.'],
    ['650 W supply', 'PS-3730', 'Single rail, short body.'],
    ['850 W supply', 'PS-3750', 'Long body, does not fit the Compact chassis.'],
    ['Standard fan kit', 'FK-3910', 'Two chassis fans.'],
    ['High Airflow fan kit', 'FK-3930', 'Four chassis fans, deeper hub. Not available in the Compact chassis.'],
  ]);
  d.para('The 450 W supply is not released with the two highest processors, TR-3480 and TR-3490. The TR-3490 is released with the 850 W supply only.');

  d.h1('6', 'Released combinations', false);
  d.para('The list below is the complete set of restrictions that apply to the platform. Anything not restricted here can be ordered freely.');
  d.reqs([
    ['C1', 'The board must carry the same socket as the processor. TR-3410, TR-3420 and TR-3440 take BM-3610 or BM-3630. TR-3460, TR-3480 and TR-3490 take BM-3650 or BM-3670.'],
    ['C2', 'Memory capacity runs from 8 GB to 256 GB in multiples of 8 GB.'],
    ['C3', 'An order that does not state a memory capacity is built with 32 GB.'],
    ['C4', 'Memory capacity must not exceed the maximum for the fitted board: 64 GB on BM-3610, 128 GB on BM-3630, 192 GB on BM-3650, 256 GB on BM-3670.'],
    ['C5', 'Above 128 GB the Registered kit MK-3530 is required.'],
    ['C6', 'The Registered kit MK-3530 is released on BM-3650 and BM-3670 only.'],
    ['C7', 'The Registered kit MK-3530 is not released below 64 GB.'],
    ['C8', 'At 192 GB and above the High Airflow fan kit FK-3930 is required.'],
    ['C9', 'The eight-slot board BM-3670 is released with TR-3480 and TR-3490 only.'],
    ['C10', 'The Compact chassis CH-3810 accepts BM-3610 and BM-3630 only.'],
    ['C11', 'The High Airflow fan kit FK-3930 cannot be fitted in the Compact chassis CH-3810.'],
    ['C12', 'The 850 W supply PS-3750 cannot be fitted in the Compact chassis CH-3810.'],
    ['C13', 'The 450 W supply PS-3710 is not released with TR-3480 or TR-3490.'],
    ['C14', 'The TR-3490 is released with the 850 W supply PS-3750 only.'],
  ]);

  d.h1('7', 'Firmware', false);
  d.para('The TR-3490 needs platform firmware 3.40.06 or later, which is factory-loaded on every machine built from 2026-08-12. Machines returned for a processor upgrade are re-flashed as part of the upgrade. The firmware level does not affect any of the restrictions in Section 6.');
  d.h1('8', 'Orders in progress', false);
  d.para('Orders acknowledged before the release date of this bulletin are built to the combinations that were in force when they were acknowledged, with two exceptions. An order carrying the 850 W supply in a Compact chassis is held and the customer is contacted, because that build can no longer be produced. An order carrying a memory capacity above the maximum of its board was never producible and is also held.');
  d.para('The order desk holds a list of the affected acknowledgements and works through it with the account managers. No order is changed without the customer agreeing to the change in writing.');

  d.h1('9', 'Spares and field replacement', false);
  d.para('Field replacement of a board is limited to a board of the same socket, because a change of socket is a change of processor and therefore a change of the whole build. Where a board is no longer produced, the replacement listed below is supplied and the machine keeps its original memory capacity.');
  d.tcap('Table 9-1   Board replacements');
  d.table([120, 120, 242], ['Board fitted', 'Replacement', 'Note'], [
    ['BM-3610', 'BM-3610', 'In production.'],
    ['BM-3630', 'BM-3630', 'In production.'],
    ['BM-3650', 'BM-3650', 'In production.'],
    ['BM-3670', 'BM-3670', 'In production. Allocated stock, two weeks notice.'],
  ]);
  d.para('Fan kits, supplies and memory modules are stocked in Delft and in the regional depots. The Registered modules are stocked in Delft only and are shipped overnight to the depots on demand.');

  d.h1('10', 'Acknowledgement', false);
  d.tcap('Table 10-1   Bulletin acknowledgement');
  d.table([120, 150, 100, 112], ['Function', 'Name', 'Date', 'Signature'], [
    ['Platform Engineering', 'R. Veldkamp', '2026-08-11', ''],
    ['Order desk', 'S. Marchetti', '2026-08-12', ''],
    ['Field service', 'T. Okonkwo', '2026-08-12', ''],
  ]);
  d.para('Bulletin queries: platform.engineering@kelvara-systems.example', { size: 8.8, color: GRAY, after: 0 });

  return d;
}

write(build(), 'd2_KS-EB-3400-07_processor_board_memory.pdf');
