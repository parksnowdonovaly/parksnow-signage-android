# Lokálna správa a REST API

Na obrazovke ParkSnow vyberte **Spustiť lokálny server**. Predvolený port je **8090**. Port možno zmeniť v rozsahu 1024 až 65535 pred spustením služby. ParkSnow si naposledy zvolený port zapamätá a zobrazí lokálne adresy. Použite adresu HTTPS, napríklad `https://192.168.4.54:8090/`.

Na Androide 17 povoľte prístup k lokálnej sieti. Ak povolíte notifikácie, notifikácia umožní otvoriť ParkSnow alebo zastaviť server. Službu možno zastaviť aj v ParkSnow. Pokračuje pri prechode na plochu alebo do inej aplikácie. Po reštarte Androidu, vynútenom zastavení alebo ukončení procesu systémom ju spustite na obrazovke ParkSnow.

## Prvé pripojenie a nastavenie

1. V ParkSnow zvoľte **Odtlačok certifikátu TLS (SHA-256)**. Na každom zariadení vzniká samostatný certifikát podpísaný zariadením a súkromný kľúč sa uloží do Android Keystore.
2. Pri prvom otvorení HTTPS adresy môže prehliadač zobraziť upozornenie pre nedôveryhodný certifikát alebo lokálnu IP adresu. V podrobnostiach certifikátu porovnajte SHA‑256 s hodnotou z obrazovky. Pokračujte iba vtedy, ak sa zhoduje a prehliadač umožňuje dôverovať tomuto spojeniu. Pri zmene odtlačku overenie zopakujte.
3. Na zariadení vyberte **Zobraziť kód nastavenia**. Na overenej HTTPS stránke zadajte šesťmiestny číselný kód (napríklad `123 456`; medzera je voliteľná), vlastné používateľské meno a heslo s aspoň 12 znakmi. Kód platí 15 minút od spustenia servera, po použití zmizne a už sa nedá použiť.
4. Pri ďalšom prístupe použite svoj účet. V časti **Účty** môže Admin vytvárať a odstraňovať ďalšie účty. Admin nemôže odstrániť účet, ktorým je práve prihlásený.

Heslá sú uložené v súkromnom úložisku mimo automatických záloh ako PBKDF2-HMAC-SHA256 hashe so samostatnou náhodnou soľou a 600 000 iteráciami. Aplikácia obmedzuje prihlasovacie a nastavovacie pokusy na osem za päť minút z jednej adresy aj celkovým limitom. Administrácia je určená pre dôveryhodnú LAN alebo existujúcu VPN.

| Rola | Práva |
| --- | --- |
| Admin | Stav, spoločný plán médií s časovou platnosťou, správa účtov a ovládanie obrazovky |
| Editor | Stav, médiá, ich poradie a časová platnosť. Nemôže meniť systémové nastavenia ani používateľov. |

## REST API

Všetky dátové trasy vyžadujú reláciu. Po úspešnom prihlásení posielajte v hlavičke `Authorization: Bearer …` hodnotu `token` z odpovede. Relácia zanikne po odhlásení, odstránení účtu, reštarte servera, 30 minútach bez API aktivity alebo najneskôr po ôsmich hodinách. Od 1.0.5 web uchováva token aj v sessionStorage aktuálnej karty a po refreshi overí identitu cez `/api/v1/auth/session`. Pri neplatnej relácii API vráti `401`, pri nedostatočnej role `403`. Zmeny a prihlasovanie posielajte cez HTTPS.

| Metóda a cesta | Telo alebo výsledok |
| --- | --- |
| `GET /api/v1/auth/state` | Verejný údaj `setupRequired` pre prihlasovaciu stránku |
| `POST /api/v1/auth/setup` | JSON s poľami `code`, `username`, `password`. Len pri prvom nastavení |
| `POST /api/v1/auth/login` | JSON s poľami `username`, `password`. Vráti `token` a objekt `user` |
| `POST /api/v1/auth/logout` | Ukončí aktuálnu reláciu |
| `GET /api/v1/users` | Zoznam účtov. Admin |
| `POST /api/v1/users` | JSON s poľami `username`, `password`, `role` (`ADMIN` alebo `EDITOR`). Admin |
| `DELETE /api/v1/users` | JSON s poľom `username`. Ukončí aj relácie účtu. Admin |
| `GET /api/v1/health` | Stav služby |
| `GET /api/v1/status` | Identifikátor služby, verzia APK, port a počet sekúnd od spustenia služby |

Ovládanie displeja opisuje [Philips SICP a ručné prepínanie](philips-sicp.md).

Správu médií, priameho poradia a časovej platnosti opisuje [dokumentácia obsahu](media-program.md).

## Rozšírené funkcie zariadenia

Nastavenia, stav a ovládanie prehrávača, zmena vlastného hesla a zablokovaný plán podielov sú popísané v [Zariadenie a prehrávanie](device-and-playback.md). Streamovaný export súborov a priame poradie sú v [Pláne médií](media-program.md). Napájanie SICP má samostatné jednorazové lokálne povolenie, pozri [Philips SICP](philips-sicp.md).

## Zabudnuté webové heslo (od 1.0.3)

Na TV odomknite nastavenia existujúcim štvorciferným PIN-om. V **Webová administrácia** vyberte **Obnoviť webové heslo: meno účtu**. Tlačidlá sa zobrazujú iba pre existujúcich administrátorov. TV zobrazí meno účtu a samostatný šesťmiestny kód obnovy.

Na prihlasovacej stránke webu vyberte **Zabudnuté heslo**, zadajte zobrazené meno, kód a nové heslo s minimálne 12 znakmi. Po úspechu sa prihlásite novým heslom; predchádzajúce webové relácie sa zneplatnia. PIN TV, ostatné účty, médiá a konfigurácia zostávajú zachované.

`POST /api/v1/auth/recover` prijíma JSON `{username, code, password}`. Vyžaduje samostatný kód vydaný z odomknutého lokálneho rozhrania; web nemá endpoint na vydanie ani čítanie kódu. Kód je viazaný na zvoleného Admina, má životnosť päť minút a najviac osem pokusov; úspech, zrušenie alebo reštart servera ho zneplatní. Neplatný, spotrebovaný alebo expirovaný kód vráti `403 recovery_unavailable`. Sieťové obmedzenie pokusov sa uplatňuje navyše, nezávisle od bežného prihlásenia. Nový kód možno vytvoriť iba na TV za PIN-om. Vydanie nového kódu zruší predchádzajúci. Kódy ani heslá sa nelogujú a neukladajú do konfigurácie.

## Správa používateľov vo verzii 1.0.4

Admin otvorí **Používatelia** v bočnom menu alebo v Nastaveniach. Formulár vyžaduje meno (3–32 znakov, písmená a–z, číslice, bodka, pomlčka alebo podčiarkovník), rolu a dvakrát rovnaké heslo s 12–128 znakmi. Meno začína písmenom alebo číslicou a server ho normalizuje na malé písmená. Predvolená rola je Editor. Limit je 32 účtov na jednu TV. Účty sa automaticky nesynchronizujú medzi televízormi.

Admin má plnú správu obsahu, používateľov, systémových nastavení a údržby. Editor spravuje obsah vrátane médií, poradia, harmonogramov a oznamov; môže meniť vlastné heslo cez Môj účet. API odmieta jeho prístup ku `/api/v1/users`, `/api/v1/settings`, ovládaniu Philips a údržbe. Skrytie administrátorských odkazov vo webe nenahrádza serverovú kontrolu oprávnení.

Existujúce API zostáva kompatibilné: `GET /api/v1/users` vracia mená a roly, `POST` prijíma `{username,password,role}` s hodnotou `ADMIN` alebo `EDITOR`, `DELETE` prijíma `{username}`. Heslá, soli a hashe sa nikdy nevracajú. Duplicitné meno alebo zakázané odstránenie vracia 409, neplatný vstup 400. Odstránenie zneplatní relácie daného účtu; vlastný účet ani posledný Admin sa nedá odstrániť. Obnova hesla Admina cez PIN na TV z verzie 1.0.3 zostáva dostupná.

## Obnovenie webovej relácie (1.0.5)

`GET /api/v1/auth/session` vyžaduje platný Bearer token a vracia iba `{user:{username,role}}`. Iná metóda vracia 405, chýbajúca/neplatná/vypršaná/zrušená relácia 401. Odpoveď má `Cache-Control: no-store`; nevracia token ani heslo.

Web uchováva nepriehľadný token v `sessionStorage` aktuálnej karty prehliadača (nie heslo, nie lokálne uloženú rolu). Po refreshi overí identitu cez nový endpoint pred otvorením administrácie. Pri 401, odhlásení alebo obnove konfigurácie token vymaže. Zmena hesla nahradí uložený token novým. Pri dočasnom výpadku siete token nevymaže; opätovné načítanie skúsi overenie znovu. Ak prehliadač sessionStorage zakáže, zostáva funkčné prihlásenie v pamäti aktuálnej stránky.

Zachované limity servera: 30 minút bez autentifikovaných požiadaviek a najviac 8 hodín od prihlásenia. Otvorená administrácia posiela stavové požiadavky, preto limit nečinnosti nie je meraním pohybu myši. Reštart servera ukončí všetky relácie. Funkcia nesľubuje trvalé prihlásenie po zatvorení prehliadača; jeho obnova kariet môže sessionStorage obnoviť, ale platnosť vždy rozhoduje server.
