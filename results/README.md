# Mérési eredmények

A szakdolgozat 7. fejezetének eredményei, rendezett formában. A számok a futások zárójelentéseiből és a futtatókörnyezet adataiból származnak. A modell- és tesztadatokat az ágensek maguk jelentették; a mentett modelleket független ellenőrzés nem vizsgálta.

- [1. Mérési elrendezés](#1-mérési-elrendezés)
- [2. A hat MCP-futás](#2-a-hat-mcp-futás)
- [3. Feladatonkénti összefoglaló](#3-feladatonkénti-összefoglaló)
- [4. Az eszközréteg megfigyelt korlátai](#4-az-eszközréteg-megfigyelt-korlátai)
- [5. D1: MCP és Playwright összehasonlítás](#5-d1-mcp-és-playwright-összehasonlítás)
- [6. A beépített asszisztens bemutatása](#6-a-beépített-asszisztens-bemutatása)
- [7. Érvényességi korlátok](#7-érvényességi-korlátok)

## 1. Mérési elrendezés

| | 1. mérés: MCP | 2. mérés: böngészős felület |
|---|---|---|
| Dátum | 2026-09-24 | 2026-10-05 |
| Feladat | mind a hat PDF ([tesztanyag](../test-material/workstation-specs/)) | csak a D1 |
| Nyelvi modell | Opus 5.5 (`claude-opus-5-5`) | Opus 5.5 (`claude-opus-5-5`) |
| Ágensek | 6, párhuzamosan, Claude Code-ból indítva | 1 |
| Eszközök | az ai.modeling MCP-szerver modellezési eszközei | a M.Model 14.15.0 webes felülete Playwright böngészőautomatizálással; MCP nélkül |
| Útmutatók | a szervertől lekért modellezési útmutató, szabálynyelv és tesztnyelv | a felületi munkához átírt modellezési útmutató és tesztnyelv; szabálynyelv nélkül |

Mindegyik ágens saját, kezdetben üres *workspace*-et, egy PDF-et és külön projektet kapott. Az utasítás azonos volt, csak a bemenet és a célprojekt változott. Az ágensek nem kérdezhettek vissza: a többféleképpen olvasható követelményeknél a leginkább szó szerinti olvasatot kellett választaniuk, és a döntést feltételezésként a zárójelentésbe írniuk. A feladat része volt a *checker*-vizsgálat, a konfiguráció indíthatóságának ellenőrzése (`checkModelLoads`) és legalább egy regressziós teszt, amely minden korlátozást mindkét irányban (megengedett és tiltott eset) lefed. Árakat egyik feladat sem tartalmazott.

## 2. A hat MCP-futás

Mind a hat ágens DONE állapottal zárt, mindegyik egy *product*ot hozott létre, és a konfiguráció mindegyiknél elindult. A végső *checker*-eredmény mindenhol egyetlen INFO bejegyzés volt (nincs termékkép megadva).

| Jel | Idő | Eszközhívás | Feature | Attribute | Variable | Szabály | Tesztfájl | Sikeres / összes lépés |
|---|---|---:|---:|---:|---:|---:|---:|---|
| B1 | 5 p 36 mp | 23 | 41 | 225 | 6 | 28 | 1 | 122 / 122 |
| D1 | 2 p 14 mp | 15 | 7 | 25 | 0 | 14 | 1 | 115 / 115 |
| D2 | 4 p 40 mp | 25 | 13 | 19 | 5 | 35 | 2 | 144 / 144 |
| D3 | 3 p 20 mp | 18 | 11 | 29 | 4 | 47 | 1 | 152 / 152 |
| D4 | 7 p 33 mp | 35 | 27 | 57 | 13 | 72 | 6 | 140 / 140 |
| D5 | 18 p 34 mp | 73 | 56 | 111 | 34 | 103 | 5 | 148 / 148 |

A hat futás összesen 16 tesztfájlt és 821 sikeres tesztlépést adott. A lépések között konfigurációs műveletek és állítások is vannak, ez tehát nem 821 önálló követelmény. A teszteket ugyanaz az ágens írta, amelyik a modellt építette.

## 3. Feladatonkénti összefoglaló

**B1: rendelési útmutató (7 oldal).** 35 kötelező, egyszeres választású *feature*, 225 *attribute* a dokumentum írásmódjával, a szállítási idő növekménye öt részből összeadott számított *variable*. A nyolc elérhetőségi megkötésből 10 szabály lett. A Rack Chassis 4U és a két görgőkészlet kizárását az ágens először egyetlen, két célpontú *not with* szabályba írta; a regressziós teszt kimutatta, hogy a görgők választhatók maradtak, ezért célpontonként külön szabályt írt.

**D1: platformválasztás (3 oldal).** 6 kötelező és 1 opcionális *feature*, 12 páronkénti kizárás és egy implikáció (Fibre Bulkhead → Elite). A „legfeljebb egy hátsó kiegészítő” előíráshoz nem kellett szabály, mert egy *optional, single-selection feature* ugyanezt adja. A teszt a dokumentum 7. szakaszának mintarendelését is végigjátssza.

**D2: processzor, alaplap, memória (5 oldal).** A foglalat a processzorból következik (csak olvasható), a memóriakapacitás 8 és 256 GB közötti szám 32 GB alapértékkel. A 8 GB-os lépésközt egy rejtett maradék-*variable* kényszeríti ki. A tesztek a 64, 128 és 192 GB körüli határokat is vizsgálják.

**D3: hűtési minősítés (5 oldal).** A processzor hőterheléséből T1–T4 hőosztály adódik, abból a megengedett hűtő, a minimális ventilátorszám és a rögzítőkeret. Az ágens észrevette, hogy a dokumentum egyik példamondata ellentmond a kompatibilitási táblázatnak, és a táblázatot követte.

**D4: munkahely-kialakítás (7 oldal).** Egyetlen *product* fogja össze a tornyot, a kijelzőt, a dokkolót és a szünetmentes tápegységet, mert közös szabályokon osztoznak. A szükséges tápegységméret a fogyasztásból, az 1,35-ös tartaléktényezőből és a katalógus méreteiből adódik. A két mintakonfiguráció 171 W és 547 W toronyfogyasztást, illetve 205 W és 610 W szünetmentes terhelést ad, egyezően a dokumentummal.

**D5: klaszterkövetelmények (8 oldal).** A legnagyobb feladat: két torony feltételes jelenléte, darabszámok, foglalat- és meghajtókapacitás, a teljes rendszer fogyasztása. A dokumentum szándékosan több helyen ellentmond önmagának; az ágens a döntéseit feltételezésként sorolta fel. Megtalálta a csak lábjegyzetben szereplő követelményt is (az RS-6710 modul elvesz egy foglalatot és 15 W-tal növeli a fogyasztást). A dokumentum mintapéldája tornyonként 362 W-ot és összesen 814 W-ot ad, a modell ezt reprodukálja.

## 4. Az eszközréteg megfigyelt korlátai

Az ágensek által jelentett, a futások alatt észlelt viselkedés:

| Megfigyelés | Terület | Jelentette |
|---|---|---|
| Egy regressziós tesztfájl csak egy `product` parancsot tartalmazhat, a tesztnyelv leírása ezt nem közölte. | Regressziós teszt | D2, D3, D4, D5 |
| A több célpontú *not with* (`<!>`) szabály csak a célpontok együttes kiválasztását tiltja. A *checker* nem jelez hibát, a modell betölt. | Szabályok | B1, D5 |
| A konfigurátor nem mindig szürkíti ki azt az *attribute*-ot, amely számított értéken vagy még eldöntetlen opcionális *feature*-ön keresztül ütközik, bár a kiválasztását elutasítja. | Futtatókörnyezet | D4, D5 |
| Egy elutasított `set_value` nem állítható be tesztben a teszt hibája nélkül. | Regressziós teszt | D2 |
| A lebegőpontos érték ábrázolási hibával olvasódik vissza (626.4 → 626.4000000000001). | Futtatókörnyezet | D4 |

## 5. D1: MCP és Playwright összehasonlítás

Ugyanaz a D1 PDF és ugyanaz a nyelvi modell, egyszer az MCP-eszközökkel, egyszer a webes modellező grafikus felületén, Playwright böngészőautomatizálással.

| Mutató | MCP | Böngészős UI | Arány |
|---|---|---|---:|
| Eltelt idő | 2 p 14 mp | 27 p 26 mp | 12,3× |
| Eszközhívás | 15 | 260 | 17,3× |
| LLM API-kérés | 15 | 140 | 9,3× |
| Feature / attribute | 7 / 25 | 7 / 23 | |
| Szabály | 14 | 20 | |
| Sikeres tesztlépés | 115 / 115 | 174 / 174 | |
| Záró kontextus (token) | 79 135 | 336 182 | 4,25× |
| Cache-írás (token) | 77 508 | 329 315 | 4,2× |
| Cache-olvasás (token) | 926 525 | 26 232 855 | 28× |
| Becsült API-költség | kb. 0,67 USD | kb. 7,4 USD | kb. 11× |

A két modell tartalma megegyezik: ugyanaz a 12 páronkénti kizárás és a Fibre Bulkhead → Elite implikáció. A szabályszám eltérése az aktiválásból jön (az MCP-változatban egy közös szabály, a felületiben hét külön).

A böngészős futás idejének nagy részét a *rule sheet* *drag and drop* kezelése vitte el: a látható üres helyre ejtett elem a vászonra került, de nem kapcsolódott a szabályhoz, ezt csak a hiányzó összekötő vonal és a mentés utáni *checker*-hiba jelezte. A regressziós teszthez az ágens minden elem UUID-jét egyenként másolta ki, mert a felületi tesztszerkesztő nem fordítja le a neveket.

A költség listaáras becslés (1 millió tokenre 4 USD bemenet, 20 USD kimenet, 0,20 USD cache-olvasás, 5 USD rövid idejű cache-írás), a szöveghosszból becsült kimenettel. A gondolkodási tokenek a naplókban nem látszanak, ezért mindkét összeg alulbecsült, és az előkészítés sincs benne. A viszonyítási alap egy felületet vezérlő ágens, nem emberi modellező.

## 6. A beépített asszisztens bemutatása

A TRAVERSE lakóautó-példa a beépített AI-panel működését mutatja be ([bemeneti dokumentumok](../test-material/traverse-demo/)). Ez működési illusztráció, nem teljesítménymérés. A bemutatóban a felületen DeepSeek V4 Flash néven megjelenő modell dolgozik.

| | |
|---|---|
| ![7.1. ábra](screenshots/7.1-terv-vegrehajtasa-ai-panelen.png) **7.1.** A TRAVERSE-terv végrehajtása az AI-panelen | ![7.2. ábra](screenshots/7.2-letrehozott-termek-valtozasjelolesek.png) **7.2.** A létrehozott termék és az AI-változásjelölések |
| ![7.3. ábra](screenshots/7.3-modell-a-konfiguratorban.png) **7.3.** A TRAVERSE modell megnyitása a konfigurátorban | ![7.4. ábra](screenshots/7.4-alaptomeg-javitasa-valtozasnezet.png) **7.4.** Az alaptömeg javítása (2180 kg → 2200 kg) a körhöz kötött változásnézetben |

## 7. Érvényességi korlátok

- Minden feladathoz egyetlen futás tartozik, a szórás nem ismert.
- A dokumentumok szintetikusak, legfeljebb nyolcoldalasak, szöveges PDF-ek.
- Egyetlen nyelvi modellel készült minden mérés.
- A regressziós teszteket a modellt építő ágens írta, a mentett modelleket független ellenőrzés nem vizsgálta.
- Az emberi ellenőrzés és javítás időigénye nincs mérve.
- A tesztkészlet a vizsgált modellnek nem bizonyult elég nehéznek: a szándékos ellentmondásokon kívül nem mutatta meg a megközelítés határait.
