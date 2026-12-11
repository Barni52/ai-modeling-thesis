'use strict';

const { Doc, assemble, textWidth, A4W, A4H, ML, MR, CW, NAVY, GRAY, BLACK, LINE } = require('./pdf-engine.js');
const fs = require('fs');

function letterhead(d, docType) {
  d.newPage();
  d.rect(ML, A4H - 96, CW, 40, NAVY);
  d.text(ML + 14, A4H - 78, 'NORDWIND', 17, true, '1 1 1');
  d.text(ML + 14 + textWidth('NORDWIND', 17, true) + 8, A4H - 78, 'CAMPER', 17, false, '0.72 0.80 0.92');
  const addr = 'NORDWIND Camper GmbH  |  Gewerbering 14  |  24537 Neumünster  |  Germany';
  d.text(A4W - MR - 14 - textWidth(addr, 7, false), A4H - 76, addr, 7, false, '0.82 0.87 0.95');
  d.y = A4H - 122;
  d.text(ML, d.y, docType.toUpperCase(), 10, true, NAVY);
  d.y -= 8;
}

function buildSpec(tocEntries) {
  const d = new Doc({
    company: 'NORDWIND Camper GmbH',
    docId: 'NW-PS-2027-004',
    rev: 'C',
    footerLeft: 'Internal  |  Uncontrolled copy when printed',
  });

  letterhead(d, 'Product Specification');
  d.para('TRAVERSE Camper Van Conversion Program', { size: 16, bold: true, after: 2 });
  d.para('Model Year 2027  |  TRAVERSE 540 / 600 / 640', { size: 10.5, color: GRAY, after: 14 });

  d.kv([
    ['Document no.', 'NW-PS-2027-004'],
    ['Revision', 'C'],
    ['Status', 'Released'],
    ['Classification', 'Internal'],
    ['Effective date', '2026-08-15'],
    ['Document owner', 'Product Management'],
    ['Supersedes', 'NW-PS-2027-004 Rev B (2026-06-10)'],
  ]);

  d.h2('Approvals');
  d.table([70, 110, 160, 80], ['Action', 'Name', 'Function', 'Date'], [
    ['Prepared', 'A. Keller', 'Product Management', '2026-08-11'],
    ['Reviewed', 'M. Ilves', 'Vehicle Engineering', '2026-08-13'],
    ['Released', 'S. Brandt', 'Head of Product', '2026-08-15'],
  ]);

  d.h2('Revision history');
  d.table([40, 78, 364], ['Rev', 'Date', 'Description'], [
    ['A', '2026-03-02', 'Initial Model Year 2027 release: base vehicle program (Section 3) and interior program (Section 4).'],
    ['B', '2026-06-10', 'Electrical system program added (Section 5).'],
    ['C', '2026-08-15', 'Climate, water and exterior program added (Section 6). Mass and payload accounting formalised (Section 7). Verification appendix added (Appendix A).'],
  ]);

  d.h2('Contents');
  d.tocBlock(tocEntries.length ? tocEntries : [
    { label: '1  Purpose and scope', page: 0 }, { label: '2  Definitions', page: 0 },
    { label: '3  Base vehicle program', page: 0 }, { label: '4  Interior program', page: 0 },
    { label: '5  Electrical system program', page: 0 }, { label: '6  Climate, water and exterior program', page: 0 },
    { label: '7  Mass and payload accounting', page: 0 }, { label: 'Appendix A  Verification', page: 0 },
  ]);

  d.h1('1', 'Purpose and scope', true);
  d.para('This specification defines the customer-orderable option program of the TRAVERSE camper van conversion for Model Year 2027, covering the body variants TRAVERSE 540, 600 and 640. It states which options exist, their mass effects, and the requirements governing which combinations may be sold. This document is the single binding source for the Model Year 2027 sales configurator dataset.');
  d.para('Unless a table states otherwise, each selection group offers its options as alternatives: exactly one option of the group is fitted to every vehicle. Items marked optional may be left out. Counted items state their permitted range.');
  d.para('The word shall denotes a binding requirement. An option is offered when it can be selected in the sales configurator for the vehicle in question; combination requirements restrict this on the stated conditions.');

  d.h1('2', 'Definitions');
  d.table([120, 362], ['Term', 'Definition'], [
    ['Base mass', 'Mass of the converted body variant ex works, before any selection. Values in Table 3-1.'],
    ['Mass effect', 'Mass an option adds to the vehicle when fitted, in kg.'],
    ['Laden mass', 'Base mass of the selected body variant plus the mass effect of every other selected option and fitted item plus the fresh water ballast. See Section 7.'],
    ['Fresh water ballast', 'Accounting mass of the fresh water tank contents, taken as full. See REQ-720.'],
    ['Payload reserve', 'Permitted gross mass minus laden mass. See REQ-730.'],
    ['Berth', 'One sleeping place.'],
    ['230 V load', 'An appliance drawing 230 V alternating current when in operation. Loads are listed in Table 5-4.'],
    ['Shore connection', 'Exterior 230 V inlet (CEE) supplying the vehicle from mains power while parked.'],
  ]);

  d.h1('3', 'Base vehicle program', true);
  d.h2('3.1  Body variants');
  d.tcap('Table 3-1   Body variants (select exactly one)');
  d.table([90, 80, 90, 110, 112], ['Variant', 'Length', 'Roof', 'Base mass', 'Permitted gross mass'], [
    ['TRAVERSE 540', '5.40 m', 'standard', '2180 kg', '3500 kg'],
    ['TRAVERSE 600', '6.00 m', 'standard', '2260 kg', '3500 kg'],
    ['TRAVERSE 640', '6.40 m', 'high roof', '2390 kg', '3500 kg'],
  ]);
  d.h2('3.2  Drivetrain');
  d.tcap('Table 3-2   Drivetrain options (select exactly one per group)');
  d.table([100, 260, 122], ['Group', 'Option', 'Mass effect'], [
    ['Engine', '120 hp diesel', '0 kg'],
    ['Engine', '140 hp diesel', '+15 kg'],
    ['Engine', '180 hp diesel', '+25 kg'],
    ['Gearbox', '6-speed manual', '0 kg'],
    ['Gearbox', '8-speed automatic', '+18 kg'],
    ['Drive', 'front-wheel drive', '0 kg'],
    ['Drive', 'all-wheel drive', '+85 kg'],
  ]);
  d.h2('3.3  Requirements');
  d.reqs([
    ['REQ-310', 'The 8-speed automatic gearbox shall not be combinable with the 120 hp engine.'],
    ['REQ-320', 'All-wheel drive shall require the 140 hp or the 180 hp engine.'],
  ]);

  d.h1('4', 'Interior program');
  d.h2('4.1  Sleeping layout');
  d.tcap('Table 4-1   Sleeping layouts (select exactly one)');
  d.table([230, 80, 172], ['Layout', 'Berths', 'Mass effect'], [
    ['rear lounge, converting to double bed', '2', '210 kg'],
    ['transverse fixed double bed', '2', '245 kg'],
    ['longitudinal fixed double bed', '2', '255 kg'],
    ['bunk beds', '4', '290 kg'],
  ]);
  d.h2('4.2  Kitchen');
  d.tcap('Table 4-2   Kitchen options (select exactly one)');
  d.table([310, 172], ['Option', 'Mass effect'], [
    ['outdoor kitchen only', '35 kg'],
    ['compact galley, gas hob', '95 kg'],
    ['full galley, induction hob', '140 kg'],
  ]);
  d.para('A compressor refrigerator is standard with every kitchen option. It operates on 12 V DC and is not a 230 V load.', { size: 8.8, color: GRAY });
  d.h2('4.3  Washroom');
  d.tcap('Table 4-3   Washroom options (select exactly one)');
  d.table([310, 172], ['Option', 'Mass effect'], [
    ['none', '0 kg'],
    ['compact wet room', '75 kg'],
    ['separate shower cubicle', '115 kg'],
  ]);
  d.h2('4.4  Requirements');
  d.reqs([
    ['REQ-410', 'Bunk beds shall be offered on the TRAVERSE 640 only.'],
    ['REQ-420', 'The separate shower cubicle shall be offered on the TRAVERSE 640 only.'],
    ['REQ-430', 'The number of berths shall be shown to the customer and shall follow Table 4-1.'],
  ]);

  d.h1('5', 'Electrical system program', true);
  d.para('Introduced with Revision B. The customer selects a leisure battery type and the number of batteries fitted, optionally adds solar panels, and optionally adds an inverter, an alternator charger and a shore connection.');
  d.h2('5.1  Leisure batteries');
  d.tcap('Table 5-1   Battery types (select exactly one type; all fitted batteries are of the selected type)');
  d.table([170, 100, 100, 112], ['Type', 'Mass per unit', 'Usable capacity', 'Quantity'], [
    ['AGM', '30 kg', '0.6 kWh', '1 to 3'],
    ['lithium 100 Ah', '12 kg', '1.2 kWh', '1 to 3'],
    ['lithium 200 Ah', '22 kg', '2.4 kWh', '1 to 3'],
  ]);
  d.h2('5.2  Solar panels');
  d.tcap('Table 5-2   Solar panels (optional; 0 to 4 panels)');
  d.table([170, 100, 100, 112], ['Panel rating', 'Mass per unit', 'Output', 'Quantity'], [
    ['100 W', '9 kg', '100 W', '0 to 4'],
    ['180 W', '14 kg', '180 W', '0 to 4'],
  ]);
  d.para('A roof mounting kit of 4 kg is required whenever at least one panel is fitted; it is included once regardless of the number of panels.', { size: 8.8, color: GRAY });
  d.h2('5.3  Inverter, alternator charger, shore connection');
  d.tcap('Table 5-3   Power conversion and supply');
  d.table([120, 240, 122], ['Group', 'Option', 'Mass effect'], [
    ['Inverter', 'none', '0 kg'],
    ['Inverter', '1000 W', '9 kg'],
    ['Inverter', '2000 W', '14 kg'],
    ['Inverter', '3000 W', '21 kg'],
    ['Alternator charger', 'none', '0 kg'],
    ['Alternator charger', '30 A', '4 kg'],
    ['Alternator charger', '50 A', '6 kg'],
    ['Shore connection', 'optional: 230 V CEE inlet', '8 kg'],
  ]);
  d.h2('5.4  230 V loads');
  d.tcap('Table 5-4   Fitted 230 V loads by originating option');
  d.table([300, 182], ['Load', 'Draw'], [
    ['induction hob (full galley)', '2000 W'],
    ['roof air-conditioning unit', '1900 W'],
    ['under-seat air-conditioning unit', '1500 W'],
    ['combined water and air boiler, electric element', '1200 W'],
    ['10 L boiler, electric element', '850 W'],
    ['underfloor heating circulation pump', '90 W'],
  ]);
  d.h2('5.5  Requirements');
  d.reqs([
    ['REQ-510', 'AGM batteries shall not be combinable with an inverter above 1000 W.'],
    ['REQ-520', 'The 3000 W inverter shall require at least two lithium batteries.'],
    ['REQ-530', 'The 50 A alternator charger shall be offered with lithium battery types only.'],
    ['REQ-540', 'An inverter shall be fitted whose rating is at least the largest single fitted 230 V load, air conditioning excepted (REQ-625). Where no such load is fitted, no inverter is required.'],
    ['REQ-550', 'All fitted solar panels shall be of the same rating.'],
    ['REQ-560', 'The solar mounting kit (4 kg) shall be included exactly once whenever at least one panel is fitted.'],
    ['REQ-570', 'The usable battery capacity shall be shown to the customer: capacity per unit (Table 5-1) multiplied by the number of batteries fitted, in kWh.'],
    ['REQ-575', 'The total solar output shall be shown to the customer: panel rating multiplied by the number of panels fitted, in W.'],
    ['REQ-580', 'The largest single fitted 230 V load relevant for inverter sizing (air conditioning excepted, REQ-625) shall be shown to the customer, in W.'],
  ]);

  d.h1('6', 'Climate, water and exterior program', true);
  d.para('Introduced with Revision C.');
  d.h2('6.1  Heating');
  d.tcap('Table 6-1   Heating options (select exactly one)');
  d.table([310, 172], ['Option', 'Mass effect'], [
    ['none', '0 kg'],
    ['2 kW diesel air heater', '6 kg'],
    ['4 kW diesel air heater', '9 kg'],
    ['underfloor water heating', '40 kg'],
  ]);
  d.h2('6.2  Air conditioning');
  d.tcap('Table 6-2   Air-conditioning options (select exactly one)');
  d.table([310, 172], ['Option', 'Mass effect'], [
    ['none', '0 kg'],
    ['roof unit', '32 kg'],
    ['under-seat unit', '28 kg'],
  ]);
  d.h2('6.3  Water system');
  d.tcap('Table 6-3   Water system options (select exactly one per group)');
  d.table([130, 230, 122], ['Group', 'Option', 'Mass effect (empty)'], [
    ['Fresh water tank', '70 L', '8 kg'],
    ['Fresh water tank', '100 L', '11 kg'],
    ['Fresh water tank', '140 L', '15 kg'],
    ['Waste water tank', '70 L', '7 kg'],
    ['Waste water tank', '100 L', '10 kg'],
    ['Water heater', 'none', '0 kg'],
    ['Water heater', '10 L boiler', '7 kg'],
    ['Water heater', 'combined water and air boiler', '18 kg'],
  ]);
  d.h2('6.4  Exterior');
  d.tcap('Table 6-4   Exterior options');
  d.table([130, 230, 122], ['Group', 'Option', 'Mass effect'], [
    ['Roof windows', '1 to 3 windows', '6 kg each'],
    ['Awning', 'none / 3 m / 4 m', '0 / 22 / 29 kg'],
    ['Bike rack', 'none / two bikes / four bikes', '0 / 14 / 21 kg'],
  ]);
  d.h2('6.5  Requirements');
  d.reqs([
    ['REQ-610', 'The roof air-conditioning unit shall not be combinable with more than two solar panels. Rationale: shared roof area.'],
    ['REQ-615', 'The roof air-conditioning unit shall not be combinable with three roof windows. Rationale: shared roof area.'],
    ['REQ-620', 'Air conditioning of either type shall require the shore connection. While air conditioning is fitted, the shore connection shall not be deselectable.'],
    ['REQ-625', 'Air conditioning operates on shore power only and shall be disregarded for inverter sizing (REQ-540).'],
    ['REQ-630', 'Underfloor water heating shall require the combined water and air boiler.'],
    ['REQ-635', 'The combined water and air boiler shall be offered on the TRAVERSE 600 and 640 only.'],
    ['REQ-640', 'The 140 L fresh water tank shall be offered on the TRAVERSE 640 only.'],
    ['REQ-645', 'The 70 L waste water tank shall not be combinable with the 100 L or the 140 L fresh water tank.'],
    ['REQ-650', 'While no washroom is fitted, the water heater selection shall not appear in the sales configurator at all; it shall not merely be shown as unavailable.'],
    ['REQ-655', 'The 4 m awning shall be offered on the TRAVERSE 640 only.'],
    ['REQ-660', 'The four-bike rack shall require the 140 hp or the 180 hp engine.'],
  ]);

  d.h1('7', 'Mass and payload accounting', true);
  d.para('The figures below shall be maintained by the sales configurator and shown to the customer for every configuration.');
  d.tcap('Table 7-1   Customer-visible figures');
  d.table([170, 240, 72], ['Figure', 'Definition', 'Unit'], [
    ['Berths', 'per Table 4-1 (REQ-430)', 'count'],
    ['Laden mass', 'REQ-710', 'kg'],
    ['Payload reserve', 'REQ-730', 'kg'],
    ['Usable battery capacity', 'REQ-570', 'kWh'],
    ['Total solar output', 'REQ-575', 'W'],
    ['Largest 230 V load', 'REQ-580', 'W'],
  ]);
  d.reqs([
    ['REQ-710', 'The laden mass shall be the base mass of the selected body variant plus the mass effect of every other selected option and fitted item plus the fresh water ballast.'],
    ['REQ-720', 'The fresh water ballast shall be 1 kg per litre of fitted fresh water tank capacity, calculated as though the tank were full.'],
    ['REQ-730', 'The payload reserve shall be the permitted gross mass (3500 kg, Table 3-1) minus the laden mass.'],
    ['REQ-740', 'The payload reserve shall be at least 300 kg in every sellable configuration (company standard NW-QS-011). A configuration below this floor shall be rejected.'],
  ]);

  d.h1('Appendix A', 'Verification', true);
  d.h2('A.1  Reference configurations');
  d.para('The two reference configurations below shall be used to verify every release of the sales configurator dataset. REF-1 shall complete. REF-2 shall be rejected: every individual selection in it is permitted, and only the payload reserve floor (REQ-740) is violated.');
  d.tcap('Table A-1   Reference configurations');
  d.table([130, 176, 176], ['Selection', 'REF-1 "Family Touring"', 'REF-2 "Expedition"'], [
    ['Body variant', 'TRAVERSE 640', 'TRAVERSE 640'],
    ['Engine', '140 hp diesel', '180 hp diesel'],
    ['Gearbox', '6-speed manual', '8-speed automatic'],
    ['Drive', 'front-wheel drive', 'front-wheel drive'],
    ['Sleeping layout', 'transverse fixed double bed', 'bunk beds'],
    ['Kitchen', 'compact galley, gas hob', 'full galley, induction hob'],
    ['Washroom', 'compact wet room', 'separate shower cubicle'],
    ['Battery type', 'lithium 100 Ah', 'lithium 200 Ah'],
    ['Batteries fitted', '1', '3'],
    ['Panel rating', '100 W', '180 W'],
    ['Panels fitted', '2', '2'],
    ['Inverter', '1000 W', '3000 W'],
    ['Alternator charger', '30 A', '50 A'],
    ['Shore connection', 'fitted', 'fitted'],
    ['Heating', '2 kW diesel air heater', 'underfloor water heating'],
    ['Air conditioning', 'none', 'roof unit'],
    ['Fresh water tank', '100 L', '140 L'],
    ['Waste water tank', '100 L', '100 L'],
    ['Water heater', '10 L boiler', 'combined water and air boiler'],
    ['Roof windows', '1', '2'],
    ['Awning', '3 m', '4 m'],
    ['Bike rack', 'none', 'four bikes'],
  ]);
  d.tcap('Table A-2   Expected figures');
  d.table([160, 160, 162], ['Figure', 'REF-1', 'REF-2'], [
    ['Laden mass', '3037 kg', '3428 kg'],
    ['of which fresh water ballast', '100 kg', '140 kg'],
    ['Payload reserve', '463 kg', '72 kg'],
    ['Berths', '2', '4'],
    ['Usable battery capacity', '1.2 kWh', '7.2 kWh'],
    ['Total solar output', '200 W', '360 W'],
    ['Largest 230 V load', '850 W', '2000 W'],
    ['Expected outcome', 'configuration completes', 'rejected: payload reserve below 300 kg (REQ-740)'],
  ]);
  d.h2('A.2  Behaviour verification points');
  d.tcap('Table A-3   Verification points');
  d.table([50, 432], ['Point', 'Expected behaviour'], [
    ['V-01', 'REF-1 completes with a payload reserve of 463 kg, at or above the 300 kg floor.'],
    ['V-02', 'With AGM batteries selected, the 2000 W and 3000 W inverters are unavailable (REQ-510).'],
    ['V-03', 'With the full galley selected, the 1000 W inverter is unavailable, since the induction hob draws 2000 W (REQ-540).'],
    ['V-04', 'With the roof air-conditioning unit selected, a third roof window is unavailable (REQ-615) and the shore connection can no longer be deselected (REQ-620).'],
    ['V-05', 'With the washroom set to none, the water heater selection is absent from the configurator entirely (REQ-650).'],
    ['V-06', 'Underfloor water heating cannot be reached on the TRAVERSE 540: it requires the combined water and air boiler (REQ-630), which is not offered there (REQ-635).'],
    ['V-07', 'REF-2 is rejected, and the stated reason is the payload reserve floor (REQ-740).'],
  ]);

  d.finalizeFooters();
  return d;
}

function buildBulletin() {
  const d = new Doc({
    company: 'NORDWIND Camper GmbH',
    docId: 'NW-ECB-2027-014',
    rev: 'A',
    footerLeft: 'Internal  |  Uncontrolled copy when printed',
  });
  letterhead(d, 'Engineering Change Bulletin');
  d.para('Winter Package Standardisation, Model Year 2027', { size: 15, bold: true, after: 14 });
  d.kv([
    ['Bulletin no.', 'NW-ECB-2027-014'],
    ['Revision', 'A'],
    ['Status', 'Released'],
    ['Classification', 'Internal'],
    ['Effective date', '2026-09-01'],
    ['Affects', 'NW-PS-2027-004 Rev C (TRAVERSE Camper Van Conversion Program, MY2027)'],
    ['Distribution', 'Product Management, Vehicle Engineering, Sales Operations'],
  ]);
  d.h2('1  Background');
  d.para('The updated brand positioning places the TRAVERSE program as a four-season vehicle from Model Year 2027 onward; independently, a drivetrain supplier change takes effect with the same model year. The resulting change items were consolidated into one bulletin for a single configurator dataset update.');
  d.h2('2  Change items');
  d.tcap('Table 2-1   Change items');
  d.table([46, 108, 328], ['Item', 'Requested by', 'Change'], [
    ['1', 'Product Management', 'The winter insulation package becomes standard equipment on every Model Year 2027 vehicle. It shall not be deselectable. Mass effect: +55 kg. (new REQ-810)'],
    ['2', 'Vehicle Engineering', 'Technical prerequisites of the winter insulation package: the 4 kW diesel air heater, the 140 L fresh water tank, and all-wheel drive shall be fitted. (new REQ-820)'],
    ['3', 'Procurement', 'Following the drivetrain supplier change, all-wheel drive shall be offered on the TRAVERSE 600 only. (new REQ-330, amends Section 3.2)'],
  ]);
  d.h2('3  Implementation');
  d.para('Update the Model Year 2027 sales configurator dataset to reflect the change items above, then re-run the verification suite of NW-PS-2027-004 Appendix A and report the results to the document owner.');
  d.h2('Approvals');
  d.table([70, 110, 160, 80], ['Action', 'Name', 'Function', 'Date'], [
    ['Prepared', 'A. Keller', 'Product Management', '2026-08-27'],
    ['Released', 'S. Brandt', 'Head of Product', '2026-08-28'],
  ]);
  d.finalizeFooters();
  return d;
}

let spec = buildSpec([]);
spec = buildSpec(spec.toc);
fs.writeFileSync(__dirname + '/../NW-PS-2027-004_C_Product_Specification_TRAVERSE_MY2027.pdf', assemble(spec.pages));
const bulletin = buildBulletin();
fs.writeFileSync(__dirname + '/../NW-ECB-2027-014_A_Winter_Package_Standardisation.pdf', assemble(bulletin.pages));
console.log('spec pages:', spec.pages.length, ' bulletin pages:', bulletin.pages.length);
