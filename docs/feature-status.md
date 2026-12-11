# Stav pôvodného zadania – 11. december 2026

| Oblasť | Implementované v APK | Čo sa ešte musí overiť alebo dokončiť |
| --- | --- | --- |
| Samostatnosť | Lokálny server, admin assets/fonty, účty, konfigurácia, médiá a prehrávač; bez CDN | Internet potrebuje len kontrola/stiahnutie vydania |
| Médiá | MP4 cez Media3, JPG/PNG/WebP, slučka, prednačítanie, metadáta, streamovaný import a export, mazanie/premenovanie | 4K H.264/H.265 a prechody na reálnom dekodéri Philipsu |
| Plánovanie | Priamy plán, drag/drop a šípky, aktivita, dĺžka obrázkov, dátumy, dni a nočné intervaly | Hodiny zariadenia a reálne časové pásmo pri nasadení |
| Obsah | Lokálne hodiny vrátane zaradenia medzi médiá; slovenské/anglické oznamy, urgentné a vložené režimy | Vizuálny test pri 3840 × 2160 na cieľovom paneli |
| Prevádzka | Automatický server/prehrávanie pri otvorení, boot podľa oprávnení, pauza/obnova, 15-sekundové checkpointy, obnova zaseknutej video časovej osi, preskakovanie chýb a opakovanie po 60 s | Boot, uspatie, tvrdý výpadok napájania a dlhodobá prevádzka Philips/QEX |
| Web | Prihlásenie, responzívny vzhľad, SK/EN, svetlý/tmavý/systémový režim, lokálne logo a fonty, kredity | Presná vizuálna zhoda všetkých ďalších obrazoviek Anthiasu sa netvrdí |
| Bezpečnosť | Prvotný kód, PBKDF2, Admin/Editor, HTTPS, Bearer v pamäti, kontroly Origin/CSP, limity vstupov/pokusov, zmena hesla s revokáciou relácií | Reálny certifikát treba dôverovať po kontrole odtlačku |
| Zariadenie | Názov, port po reštarte, boot, zvuk, limity, rezerva, stav RAM/úložiska/IP/rozlíšenia; priame ovládanie aktívneho prehrávača | Žiadne root, Device Owner, zmeny launcheru či konfigurácie QEX |
| Philips | Model/power/source GET; jednorazovo schválený Custom; zdokumentovaný power on/off s vlastným lokálnym povolením | Test firmvéru; návrat QEX→ParkSnow je zatiaľ používateľská akcia cez notifikáciu |
| Prekrytie | Voliteľné nepretržité okno nad inou aplikáciou; spoločný prehrávač, web Admin štart/stop, lokálne vypnutie; bez SICP a časového limitu | Experimentálne; Artemis, 4K súbeh, zvuk a výkazy QEX až na reálnom Philipse. [Dokumentácia](overlay-playback.md) |
| Podiel reklamného času | Odstránený podľa rozhodnutia používateľa | Nastavenia, výpočet slotov a API sa nepoužívajú |
| Aktualizácie | GitHub Stable/Beta, streamované APK, digest a kryptografický podpis, kontrola balíka/verzie, lokálne systémové potvrdenie, záloha a obnoviteľný stav | Repozitár a distribučný podpisový kľúč zatiaľ nie sú nastavené. Úspešná systémová inštalácia sa musí potvrdiť; emulátor predtým zobrazil potvrdenie, ale Play Protect inštaláciu odmietol |
| Obnova a diagnostika | Šifrovaný export/restore, migrácia starších konfiguračných polí, transakčný žurnál, technický export, sieťový stav, deklarované aj aktívne dekodéry, počítadlá snímok, prehliadač logov a bezpečné čistenie nedokončených uploadov | Automatický downgrade APK sa nesľubuje; samostatná aktualizácia web assets je zatiaľ architektonicky oddelená budúca funkcia |

Stav viditeľnosti Android aktivity nie je dôkazom fyzicky zobrazeného zdroja na profesionálnom paneli. Aplikácia nevytvára vymyslené výkazy QEX. Automatické striedanie bolo odstránené; pôvodné API vracia 404. Žiadny výsledok emulátora nepotvrdzuje vlastnosti Philipsu.

## Jednoduchý PIN na TV – 11. december 2026

Lokálne meno/heslo Admina nahradil samostatný štvormiestny PIN. Prvé otvorenie vyžiada zvolenie a zopakovanie PIN-u. Zamknutá obrazovka obsahuje iba text a maskované číselné pole; bez loga a bez webových prihlasovacích údajov. Po štvrtej číslici sa automaticky overí. Späť vráti prehrávač, odchod/recreate zruší odomknutie.

PIN je hashovaný, päť chybných pokusov vyvolá päťminútovú blokáciu uloženú aj cez reštart procesu. Bežná aktualizácia ho zachová; export/obnova konfigurácie ani zmena webového hesla ho nemenia. Webové prihlasovanie a roly ostávajú oddelené. Pri prvom otvorení prehrávanie počká na vytvorenie PIN-u; ďalšie spustenia prehrávajú automaticky.

Overenie PIN-u: debug/release build a lint prešli. Päť instrumentačných testov overilo potvrdenie PIN-u, nesprávny PIN, uloženie hashu, trvalý limit pokusov a jeho vypršanie, poškodené úložisko, nezávislosť od webového hesla, zamknutie po recreate/pozadí, prvé aj následné automatické prehrávanie a zachovanie PIN-u pri obnove starej zálohy. Číselné zadanie sa overilo aj cez vstup emulátora; zamknutá obrazovka bola vizuálne skontrolovaná bez loga a mena účtu. Fyzický Philips sa netestoval.

Finálny debug APK je nainštalovaný na bežnom emulátore cez aktualizáciu bez odinštalovania. SHA-256 APK a živé webové súbory sa zhodujú so zostavením; účty, médiá, poradie a nastavenia zostali zachované. Obsluhe sa ponechalo prvé zvolenie vlastného PIN-u.

## Zjednodušenie pred nasadením – 11. december 2026

Podľa rozhodnutia používateľa boli odstránené automatické striedanie ParkSnow/QEX (vrátane API), samostatné playlisty, lokálny import súborov/Inbox na TV a debug časovač/receiver prepínania. Médiá, hodiny a oznamy zostávajú v spoločnom pláne; časová platnosť jednotlivých médií zostáva funkčná. TV nastavenia sú chránené lokálnym PIN-om (pozri aktualizáciu nižšie).

Staré playlisty sa jednorazovo migrujú a archivujú; programy s globálnymi harmonogramami vyžadujú kontrolu a opätovnú aktiváciu položiek, aby sa nerozšíril povolený reklamný čas. Staršie zálohy sa migrujú a odstránené nastavenia striedania sa ignorujú. Bežné čítanie plánu už playlisty nevyhodnocuje.

Overenie finálnej verzie:

- Debug aj release build a lint prešli, 30 jednotkových testov bez chyby.
- 30 instrumentačných testov prešlo na TV ARM64 emulátore API 36; jeden samostatný test podpisovania APK bol preskočený bez fixtures. Sada zahŕňa migrácie, šifrovanú obnovu, TV prihlásenie, zmiešanú slučku, prekrytie, obnovu zaseknutého prehrávača, cache náhľadov a úložisko. Prvý beh prerušil súbeh inštalácií; opakovaný samostatný beh prešiel celý.
- Chrome nad skutočným HTTPS serverom: prihlásenie, upload súboru, pridanie hodín, zmena spoločného poradia, uloženie/obnovenie časovej platnosti, desktop/mobil, SK/EN a autorský text; bez JavaScript chýb.
- API: neautorizovaný program 401; Admin aj Editor dostanú revíziu priameho plánu, pôvodný PUT programu 405, odstránené striedanie 404. Odstránený JavaScript sa už neservuje.
- Bežný debug build bol aktualizovaný cez `adb install -r`; zhodu APK overil SHA-256. Účty, mediálne súbory, ich metadáta/poradie/platnosť a nastavenia štartu ostali zachované. HTTPS server sa spustil automaticky, nové prvotné nastavenie sa nevyžaduje. Fyzický Philips sa v tejto etape netestoval.
- Rozlíšenie videí ani prednačítavanie sa touto zmenou neznižujú. Odstránenie neaktívnych funkcií zjednodušuje aplikáciu; veľká úspora CPU/RAM sa bez merania na Philipse netvrdí. Najväčším rizikom záťaže zostáva súbeh videa ParkSnow a iného prehrávača.

## Historické overenie pred zjednodušením

- Debug aj release APK sa zostavili; Android lint prešiel.
- 30 jednotkových testov: intervaly, rotácia oznamov, SICP TCP simulácia vrátane napájania, časový podiel a rozsahy sťahovania.
- 16 instrumentačných testov prešlo na ARM64 Android TV emulátore API 36. Zahŕňajú video slučku, obrázok, pauzu/pokračovanie, odmietnutie ovládania v pozadí, oznamy, hodiny, limity, metadáta, priame poradie, nočný interval, bezpečnosť nastavení, blokáciu striedania, zálohy a zmenu hesla.
- Test reálnych podpisových APK bol v tejto sade preskočený, pretože vyžaduje samostatné fixtures zo `scripts/test-apk-validation.sh`; jeho implementácia sa v tejto etape nemenila.
- Skutočný Chrome nad HTTPS serverom v emulátore: mobilný aj desktopový rozmer, SK/EN, nastavenia, zablokované napájanie bez povolenia, vypnutý plán podielov, upload dvoch súborov, poradie, dĺžka obrázka, ovládanie a zmena hesla. Originál a čiastočný HTTP prenos sa porovnali s bajtami zdrojového videa.
- Fyzický Philips ani jeho QEX neboli ovládané. Android 11 sa v tejto etape nespúšťal na samostatnom emulátore; rozhodujúce overenie cieľového hardvéru zostáva na záver.

## Spoločné poradie hodín a súborov

- Okno Pridať obsah má voľby Nahrať súbor a Hodiny, lokálny živý náhľad a dĺžku 1–300 sekúnd.
- Hodiny sú položka toho istého plánu: presun, povolenie, platnosť, pauza, ďalšia položka a opakovanie. Pôvodné periodické hodiny sa migrujú iba raz.
- Test prehrávača overil niekoľko prechodov video → hodiny → obrázok, pauzu hodín, preskočenie a slučku samostatných hodín. Testy úložiska overili poradie, plánovanie, šifrovanú zálohu/obnovu a odstránenie.
- Chrome nad serverom emulátora overil pridanie hodín, nahratie dvoch súborov cez dialóg, presun hodín medzi súbory, zmenu trvania, zachovanie po obnovení stránky a mobilný rozmer 390 px. Náhľad načítal fotografiu aj písmo lokálne. API overilo Admin/Editor, odmietnutie neprihlásených a cudzieho Originu a validáciu trvania.
- Plán vytvorený cez web sa na emulátore prehral dvakrát v poradí video → hodiny → obrázok; priebeh sa overil cez stav prehrávača.

## Prevádzková diagnostika – 9. december 2026

- Sieť, DNS/brány, dekodéry H.264/H.265 a deklarované režimy, lokálny čas/pásmo, limity/rezerva úložiska a filtrovaný prehliadač logov sú dostupné Adminovi. Nevykonávajú sieťové skenovanie.
- Čistenie obnoví miesto po prerušených uploadoch pri štarte aplikácie aj na požiadanie; aktívne nahrávanie zdieľaný zámok chráni pred čistením.
- 30 jednotkových testov a 17 instrumentačných testov prešlo. Samostatný test so skutočnými APK navyše overil podpis, integritu, balík a verziu; v hlavnej sade je bez pripravených fixtures označený ako preskočený.
- Reálny Chrome nad serverom emulátora overil nové panely, filtrovanie logov, potvrdenie čistenia, SK/EN a šírku 390 px. Samostatne sa overilo automatické čistenie pri štarte a diagnostický export bez testovacích hesiel/tokenov.
- Systémové zálohovanie Androidu zostalo na výslovnú žiadosť používateľa zapnuté; jeho pravidlá sa nemenili.

## Nepretržité prekrytie – 9. december 2026

- Voliteľný režim bez časového limitu používa rovnaké prehrávacie jadro ako Activity. Služba vykresľuje nefocusovateľné okno nad inou aplikáciou bez zmeny zdroja a bez audio focus. Prekrytie je bez zvuku.
- Debug/release build a lint prešli, rovnako 30 jednotkových testov a kompletná regresná instrumentačná sada (test podpisových fixtures sa v nej štandardne preskakuje).
- Samostatný rozšírený dvojaplikačný test prešiel bez preskočenia: 42 sekúnd zmiešanej slučky video/hodiny/obrázok, opakované vykreslenie videa, spodná Activity stále resumed/playing, API autorizácia a Origin, ovládanie, stop, uspatie/prebudenie, reštart služby bez obnovy prekrytia a lokálne ukončenie.
- Reálny Chrome nad HTTPS v emulátore overil prihlásenie, potvrdenie a skutočný štart/stop prekrytia, SK/EN, mobilný rozmer a absenciu externých zdrojov/JS chýb.
- Overený emulátor: Android TV ARM64, API 36. Žiadny zásah do fyzického Philipsu alebo QEX. Artemis a súbežné 4K dekódovanie zostávajú na záverečné overenie.

## Obnova zaseknutého videa a živé meranie – 10. december 2026

- [Stav prehrávača](playback-health.md) obsahuje aktívny dekodér, formát a počítadlá snímok. Web obnovuje iba túto malú vzorku, keď je diagnostika viditeľná.
- Pri 30 sekundách bez posunu aktívneho videa bežný prehrávač skúsi obnovu; zaseknuté prekrytie sa odstráni. Zdravá slučka nemá časové obmedzenie. Ručná pauza a spánok kontrolu nespúšťajú.
- Debug/release zostavenie, lint a 34 jednotkových testov prešli. Z 20 instrumentačných testov prešlo 19; podpisový test vyžadujúci samostatné APK fixtures bol preskočený. Test prekrytia najprv odhalil príliš skorú kontrolu pripojenia okna; po oprave čakania prešiel jeho samostatný opakovaný beh.
- Overená bola skutočná obnova zastaveného dekodéra bez novej Activity, pauza dlhšia než prah a odstránenie zaseknutého prekrytia pri pokračujúcej spodnej testovacej aplikácii.
- Chrome nad HTTPS serverom emulátora overil rastúce počítadlá, SK/EN, šírku 390 px, ukončenie obnovovania po odchode z diagnostiky a absenciu externých zdrojov/JS chýb.
- Výkon Philipsu ani správanie Artemisu sa týmito testami nepotvrdzuje.

## Úspornejšie náhľady médií – 10. december 2026

- Náhľady majú súkromnú atomickú cache do 16 MiB/256 záznamov, kontrolný súčet a obnovu poškodených/prerušených dát. Rešpektujú rezervu úložiska; pri jej nedostatku sa výsledok neukladá.
- Naraz sa vytvára jeden náhľad; opakovaný náhľad z cache nevyžaduje ďalší video dekodér. Autentifikácia zostáva povinná aj pri cache hit.
- Prešlo päť nových instrumentačných testov: skutočné video a obrázok, opätovné použitie po vytvorení novej inštancie, poškodenie/zmena zdroja, oba limity a rezerva, súbežné požiadavky, API autorizácia a odstránenie média aj cache.
- Debug/release zostavenie a lint prešli. Chrome overil tri načítania náhľadu cez HTTPS pri pokračujúcom vykresľovaní videa, bez zisteného zaseknutia alebo JS chyby.
- Finálne APK bolo aktualizované v hlavnom balíku emulátora; kontrolný súčet zodpovedá buildu. Médiá, účty a nastavenia zostali zachované; prvotné nastavenie sa znova nevyžaduje.

## Pôvodné zamknutie TV nastavení a autor – nahradené PIN-om

- Lokálne nastavenia vyžadujú existujúce meno a heslo Admina. Pred prvým účtom sa zobrazí iba úvodný prístup do webu; poškodené účty nezapnú úvodné nastavenie.
- Odomknutie je len v pamäti aktuálnej obrazovky. Odchod do pozadia/recreate ho zruší. Overovanie hesla beží mimo UI vlákna, pokusy sú obmedzené; Editor je odmietnutý.
- Webová pätička na prihlásení aj v administrácii uvádza „Systém vytvoril Timotej Kozaňák“ a zodpovedajúci anglický preklad.
- Debug/release zostavenie a lint prešli. Dva instrumentačné testy overili prvotné nastavenie bez odkrytia nastavení, Admin/Editor, nesprávne aj zmenené heslo, limit pokusov, poškodené účty a uzamknutie po recreate/pozadí. Chrome overil pätičku pred aj po prihlásení v SK/EN.
- Aktualizácia bola nainštalovaná do hlavnej aplikácie v emulátore; účet, médiá, plán a nastavenia zostali zachované. Žiadny zásah do fyzického Philipsu alebo QEX.
