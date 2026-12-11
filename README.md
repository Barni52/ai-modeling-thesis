# Utasításból termékmodell

**Nagy nyelvi modellre épülő asszisztens fejlesztése a CAS Merlin CPQ rendszerhez**

Szabó Barnabás BSc szakdolgozatának forráskódja, tesztanyagai és mérési eredményei. Szegedi Tudományegyetem, 2026.

Online: https://github.com/Barni52/ai-modeling-thesis

Az asszisztens természetes nyelvű utasítások és specifikációs dokumentumok (például PDF-ek) alapján hoz létre, kérdez le és módosít valódi Merlin-termékmodelleket. A modellezés eszközhívásokon keresztül történik: a nyelvi modell nem szöveget ír a modellről, hanem a Merlin Core REST API-ján dolgozik, a változások pedig a modellezőben átnézhetők és visszaállíthatók.

![Az asszisztens fő komponensei és kapcsolatai](docs/architektura.png)

*A modellezési asszisztens fő komponensei és kapcsolatai (a dolgozat 4.1. ábrája).*

## Mi található a repóban?

```
ai-modeling-thesis/
├── backend/                 ai.modeling: Spring Boot mikroszolgáltatás (Java 25)
├── frontend/                az M.Model Airbe épített AI-panel (Angular)
│   ├── ai-panel/
│   ├── icons/
│   └── i18n/
├── test-material/           a kiértékelés bemeneti dokumentumai
│   ├── workstation-specs/   hat szintetikus munkaállomás-specifikáció + generátor
│   └── traverse-demo/       a TRAVERSE-bemutató dokumentumai + generátor
├── results/                 mérési eredmények és képernyőképek
└── docs/                    ábrák
```

| Mappa | Leírás | A dolgozatban |
|---|---|---|
| [`backend`](backend/) | A háttérszolgáltatás: chat és ágensvezérlés, eszközréteg, szabálynyelv (ANTLR), *checkerek*, változásnapló és visszaállítás, MCP-szerver. | 4–5. fejezet, B. és C. melléklet |
| [`frontend`](frontend/) | Az AI-panel, a terv- és változásnézet, a chatbeli szabálydiagramok. | 6. fejezet |
| [`test-material`](test-material/) | A mérések szintetikus PDF-jei és előállításuk forrásai. | 7. fejezet, D. melléklet |
| [`results`](results/) | A hat MCP-futás, a D1 MCP–Playwright összehasonlítás és a TRAVERSE-bemutató eredményei. | 7. fejezet |

## A repó kialakítása

A repó felépítése (a mappaszerkezet, a README-k és az eredmények összefoglaló oldala) AI-asszisztens (Claude) segítségével készült, a szakdolgozathoz már meglévő anyagok átrendezésével. Ez a lépés a forráskód, a tesztanyagok és a mérési adatok tartalmát nem változtatta meg; egyetlen kivétel a TRAVERSE-generátor kimeneti útvonala, amely a repó szerkezetéhez igazodik. Az AI fejlesztés közbeni használatát a dolgozat 3.4. alfejezete írja le.

## Mi a saját munka?

A saját fejlesztés az `ai.modeling` háttérszolgáltatás és az M.Model Airbe épített AI-panel. A **Merlin Core**, az **M.Model Air** alapalkalmazás és a konfigurátor a CAS Software AG meglévő terméke; ezek nincsenek a repóban. A frontend ezért önmagában nem építhető, a backend pedig futó Merlin Core-t igényel.

## A backend felépítése

A kód a [`backend/src/main/java/com/barnabas/aimodeling`](backend/src/main/java/com/barnabas/aimodeling/) alatt található.

| Csomag | Szerep |
|---|---|
| `chat` | A chat-kör életciklusa, módok (READ, PLAN, AGENT), csatolmányok, megszakítás, a beszélgetés tárolása SQLite-ban. |
| `feature` | A modellezési eszközök területenként: *product*, *feature structure*, szabályok, *checkerek*, regressziós tesztek, fájlok, fordítások, terv, változásnapló. |
| `model` | A Merlin REST API és az eszközök adattípusai. |
| `platform` | Külső kapcsolatok: LLM-szolgáltatók (LangChain4j), MCP-szerver, Merlin REST-kliens, SSE. |
| `config` | HTTP-kliens és biztonsági beállítások. |

További fontos helyek:

- [`src/main/antlr4`](backend/src/main/antlr4/): a szabálynyelv ANTLR-nyelvtana.
- [`src/main/resources/prompts`](backend/src/main/resources/prompts/): a *system prompt* részei, a modellezési útmutató és a modellnek átadott szabálynyelvi összefoglaló.
- [`src/main/resources/db/sqlite/schema.sql`](backend/src/main/resources/db/sqlite/schema.sql): az adatbázisséma.
- [`src/main/resources/application.properties`](backend/src/main/resources/application.properties): portok, Merlin-cím, szolgáltatók ki- és bekapcsolása.

## A backend indítása

Szükséges: JDK 25 és egy elérhető Merlin Core REST API (alapértelmezés: `http://localhost:9980/core/rest`). Maven telepítése nem kell, a `mvnw` wrapper letölti.

```sh
cd backend
./run.sh        # Windows alatt: run.bat
```

Az első indítás az `api-keys.txt.example` mintából létrehozza a `src/main/resources/api-keys.txt` fájlt, majd megáll. A választott szolgáltató kulcsának megadása után az indítás megismételhető. A szolgáltatás a `9090`-es porton figyel, az MCP-végpont a `/mcp`. Részletek: [`backend/README.md`](backend/README.md).

## Eredmények röviden

- Hat szintetikus specifikáción hat Opus 5.5 ágens az MCP-eszközökkel dolgozott. Mindegyik indítható modellt és hibátlanul lefutó regressziós teszteket hozott létre, 2 p 14 mp és 18 p 34 mp közötti idő alatt.
- Ugyanaz a D1 feladat a webes felületen, Playwright böngészőautomatizálással 27 p 26 mp-ig tartott és 260 eszközhívást igényelt, szemben az MCP-futás 2 p 14 mp-ével és 15 hívásával. A két modell tartalma megegyezett.

A részletek és az érvényességi korlátok: [`results/README.md`](results/README.md).
