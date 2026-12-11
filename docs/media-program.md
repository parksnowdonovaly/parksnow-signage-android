# Plán prehrávania a médiá

Používateľská administrácia používa priamy **Plán prehrávania**, bez samostatnej sekcie playlistov. Vyberte **Pridať obsah → Nahrať súbor** alebo pretiahnite viac súborov do oblasti nahrávania. Záložka **Hodiny** ponúka živý lokálny náhľad a dĺžku 1–300 sekúnd. Po pridaní sú hodiny normálnou položkou toho istého poradia, napríklad video → hodiny → obrázok → video. Nový obsah sa pridáva na koniec. Hodiny možno presúvať, upravovať, deaktivovať, plánovať a mazať rovnako ako súbory. K dispozícii sú priebeh nahrávania, vyhľadávanie, filtre, náhľady, premenovanie, vypnutie a mazanie médií.

Poradie zmeníte presunutím riadka alebo šípkami. Uloží sa atomicky; súbežné zmeny poradia chránia revízie. Pri úprave média nastavíte dĺžku obrázka alebo hodín (1–300 sekúnd), dni týždňa, denný interval a dátumy platnosti. Prázdne obidva časy znamenajú celý deň. Začiatok je zahrnutý, koniec vylúčený. Nočný interval sa viaže na deň aj dátum začiatku; napríklad pondelok 22:00–02:00 zahŕňa utorok 01:00. Časové pásmo je uvedené v prehľade zariadenia.

Videá sa dohrávajú a nový výber sa použije na hranici položiek. Časy teda riadia zaradenie média, nie tvrdé odstrihnutie už prehrávaného videa. Ak nie je dostupné žiadne médium, zobrazia sa lokálne hodiny. Staré playlisty sa jednorazovo prevedú na priamy plán. Záložný playlist určí poradie a trvanie; ostatné položky sa zachovajú vypnuté. Ak starý program používal globálne harmonogramy, prevedené položky zostanú vypnuté a web upozorní na kontrolu platnosti pred ručnou aktiváciou. Pôvodný program zostane v konfigurácii ako neaktívny `legacyProgram` archív. Samostatný editor ani vykonávanie playlistov už neexistujú.

Metadáta rozlíšenia a dĺžky sa načítavajú bez dekódovania celého videa. Malá disková cache sa dá znovu vytvoriť. Sťahovanie z TV sa streamuje; pri veľkých súboroch web využíva ukladanie do súboru v Chrome/Edge. Prehliadače bez tohto rozhrania majú webový limit stiahnutia 128 MiB, aby nevytvárali veľké objekty v pamäti.

## API

Každá trasa vyžaduje HTTPS a reláciu Admin alebo Editor.

| Metóda a cesta | Účel |
| --- | --- |
| `GET /api/v1/media` | Knižnica v poradí; `details` obsahuje rozmery a dĺžku videa |
| `POST /api/v1/media` | Surové telo súboru s `Content-Length` a percentovo kódovaným názvom v `X-Media-Name` |
| `POST /api/v1/media/clock` | JSON `title`, `seconds` (celé číslo 1–300); vráti bežnú položku s `kind: "clock"`, ID `clock-UUID` a nulovou veľkosťou |
| `PUT /api/v1/media/{id}` | `title`, `enabled`, `from`, `until`, voliteľné `seconds`, `days`, `start`, `end`; poradie sa týmto nemení |
| `DELETE /api/v1/media/{id}` | Vymazanie súboru alebo hodín aj s metadátami |
| `GET /api/v1/media/{id}/preview` | JPEG náhľad a hlavičky rozmerov/dĺžky |
| `GET /api/v1/media/{id}/file` | Originál streamovaný zo súboru; podporuje jeden HTTP rozsah bajtov, 206/416 |
| `PUT /api/v1/media/order` | `revision` z GET programu a pole `ids` všetkých médií bez duplicít |
| `GET /api/v1/program` | Revízia priameho poradia a `legacyScheduleReview` upozornenie pri migrácii |
`PUT /api/v1/program` bol odstránený a vracia 405. Nastavenia jednotlivých položiek a poradie sa menia cez `/media`.

Dni sú pondelok 1 až nedeľa 7. Dátumy `YYYY-MM-DD` alebo prázdny reťazec. `seconds:null` znamená predvolenú dĺžku z nastavení. `409 program_changed` vyžaduje opätovné načítanie. Limity a rezervu úložiska nastaví Admin v [nastaveniach zariadenia](device-and-playback.md). Neúplný upload sa nezverejní a `.part` súbor sa odstráni.

Hodiny nemajú mediálny súbor: `/preview` a `/file` vracajú 404; živý náhľad používa zabalenú stránku `/clock/index.html`. API metadata sú chránené reláciou aj pre hodiny. Záloha konfigurácie obsahuje ich poradie, trvanie a časové pravidlá. Najviac 100 položiek hodín na zariadenie.

## Náhľady a záťaž zariadenia

Náhľady sa vytvárajú až na požiadanie. Obrázok sa dekóduje so zmenšením do rozmeru najviac 640 px na dlhšej strane; video používa `getScaledFrameAtTime` s hranicou 480 × 270. Naraz môže v celom procese vzniknúť jeden nový náhľad; ďalšia súbežná požiadavka dostane existujúcu chybu `429 preview_busy`.

Výsledný JPEG spolu s rozmermi a dĺžkou sa ukladá do súkromnej cache Androidu. Má limit 16 MiB a 256 záznamov, odstraňuje najstaršie použité záznamy a rešpektuje nastavenú rezervu úložiska. Prístup aktualizuje čas cache najviac raz za minútu. Pri nedostatku miesta sa náhľad odošle bez uloženia. Opakované načítanie uloženého náhľadu nespúšťa video dekodér.

Zápis je atomický, záznam obsahuje kontrolný súčet JPEG a pri čítaní má obmedzenú veľkosť. Poškodené a nedokončené záznamy sa regenerujú. Identita zahŕňa ID, veľkosť, dátum úpravy a MIME média; zmena súboru vynúti nový náhľad. Vymazanie média cez API vymaže aj jeho cache. Android ju môže bezpečne odstrániť; nie je súčasťou zálohy konfigurácie.

Cache nemení prístupové pravidlá: každý HTTP náhľad vyžaduje prihlásenie a zostáva `Cache-Control: no-store`. Originály ani prehrávacie poradie sa nemenia. Zníženie práce pri opakovaných náhľadoch nie je potvrdením výkonu súbežných 4K videí na Philipse.

Referencie: [zmenšená snímka videa](https://developer.android.com/reference/android/media/MediaMetadataRetriever#getScaledFrameAtTime(long,%20int,%20int,%20int)), [AtomicFile](https://developer.android.com/reference/android/util/AtomicFile).
