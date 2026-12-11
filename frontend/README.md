# Frontend: AI-panel az M.Model Airben

Az M.Model Air a CAS Software AG meglévő Angular-alapú webes modellezője. Ez a mappa csak a saját fejlesztésű részt tartalmazza, a teljes alkalmazás nincs benne, ezért önállóan nem építhető. A fájlok az M.Model Air `src/app` könyvtárában ugyanilyen szerkezetben helyezkednek el.

| Mappa | Tartalom |
|---|---|
| [`ai-panel/features/ai/components`](ai-panel/features/ai/components/) | A panel komponensei: beszélgetésnézet, üzenetbevitel modellválasztóval, buborékok, a terv sávja (`plan-strip`), szabálymegjelenítés a chatben, a változásnézet párbeszédablaka és részei. |
| [`ai-panel/features/ai/store`](ai-panel/features/ai/store/) | A `ChatStore` és a hozzá tartozó állapot (Angular *signals*). |
| [`ai-panel/features/ai/services`](ai-panel/features/ai/services/) | A háttérszolgáltatás HTTP- és SSE-kliense, a homlokzati *service*-ek (chat, terv, változások), a munkaterület-környezet és a beállítások tárolása. |
| [`ai-panel/features/ai/rule-rendering`](ai-panel/features/ai/rule-rendering/) | A meglévő szabálymegjelenítő csak olvasható újrahasználatához szükséges *service*-ek (szabálydiagramok a chatben). |
| [`ai-panel/features/ai/types`](ai-panel/features/ai/types/), [`pipes`](ai-panel/features/ai/pipes/), [`util`](ai-panel/features/ai/util/) | Típusok, a szolgáltatói konstansok, segédfüggvények. |
| [`ai-panel/core/data-access/ai-changes`](ai-panel/core/data-access/ai-changes/) | Az AI-változások jelöléséhez használt közös *store* (a termékfa és a szerkesztők zöld jelölései). |
| [`icons`](icons/) | A panel saját SVG-ikonjai, köztük a szolgáltatói logók. |
| [`i18n`](i18n/) | A panel angol és német fordítási kulcsai. Az alkalmazásban a meglévő fordítási fájlok `AI` ágába kerülnek. |

A frontend leírása a dolgozat 6. fejezetében található.
