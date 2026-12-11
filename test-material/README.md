# Tesztanyagok

Minden dokumentum szintetikus: a cégek, terméknevek, alkatrészkódok és adatok kitaláltak. A PDF-ek szöveges PDF-ek, saját, függőség nélküli Node.js-generátorral készültek.

## Munkaállomás-specifikációk (7. fejezet)

A [`workstation-specs`](workstation-specs/) mappa hat PDF-je a mérések bemenete.

| Jel | Fájl | Oldal | Vizsgált modellezési feladat |
|---|---|---:|---|
| B1 | [b1_KS-OG-1000-02_ordering_guide_options.pdf](workstation-specs/b1_KS-OG-1000-02_ordering_guide_options.pdf) | 7 | Sok választási lehetőség, hosszú értéklisták, nyolc elérhetőségi megkötés. |
| D1 | [d1_KS-OG-2200-01_platform_build_selections.pdf](workstation-specs/d1_KS-OG-2200-01_platform_build_selections.pdf) | 3 | Kompatibilitási táblázatok, egymásra épülő kizárások, legfeljebb egy hátsó kiegészítő. |
| D2 | [d2_KS-EB-3400-07_processor_board_memory.pdf](workstation-specs/d2_KS-EB-3400-07_processor_board_memory.pdf) | 5 | Processzor és alaplap foglalata, memóriahatárok, 8 GB-os lépésköz és alapértelmezés. |
| D3 | [d3_KS-TQ-4600-03_cooling_qualification.pdf](workstation-specs/d3_KS-TQ-4600-03_cooling_qualification.pdf) | 5 | Hőterhelésből számított osztály, hűtőválasztás, ventilátorszám és házkorlátok. |
| D4 | [d4_CG-FO-2027-118_site_fitout_specification.pdf](workstation-specs/d4_CG-FO-2027-118_site_fitout_specification.pdf) | 7 | Munkahelyi eszközök kapcsolatai, fogyasztásösszegzés, tápegységméret felfelé kerekítése. |
| D5 | [d5_CG-TD-2027-046_annex_b_cluster_requirements.pdf](workstation-specs/d5_CG-TD-2027-046_annex_b_cluster_requirements.pdf) | 8 | Több torony és kijelző, darabszámok és kapacitások, ellentmondó előírások és lábjegyzet. |

A futások eredményei: [`../results`](../results/).

## TRAVERSE-bemutató (7.5. alfejezet)

A [`traverse-demo`](traverse-demo/) mappában egy kitalált lakóautó termékspecifikációja és egy téli csomagra vonatkozó módosítási dokumentum van. Ezekkel készült a beépített AI-panel bemutatója.

- [NW-PS-2027-004_C_Product_Specification_TRAVERSE_MY2027.pdf](traverse-demo/NW-PS-2027-004_C_Product_Specification_TRAVERSE_MY2027.pdf): kiinduló termékspecifikáció
- [NW-ECB-2027-014_A_Winter_Package_Standardisation.pdf](traverse-demo/NW-ECB-2027-014_A_Winter_Package_Standardisation.pdf): módosítási dokumentum

## A PDF-ek újragenerálása

Mindkét mappában a `generator` alkönyvtár tartalmazza a forrásokat. Node.js kell hozzá, külső csomag nem.

```sh
# munkaállomás-specifikációk (dokumentumonként egy szkript)
cd workstation-specs/generator
node b1.js && node d1.js && node d2.js && node d3.js && node d4.js && node d5.js

# TRAVERSE-dokumentumok
cd traverse-demo/generator
node build-docs.js
```

A PDF-ek a `generator` fölötti mappába kerülnek. A `verify-pdf.js` a PDF szerkezetét (xref-táblát) ellenőrzi, a `layout-dump.js` a margón túlfutó szövegeket keresi.
