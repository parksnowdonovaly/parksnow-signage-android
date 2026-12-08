# Philips SICP a ručné prepínanie

ParkSnow používa zdroj **Custom**, ktorý už má na obrazovke priradený QEX. Ak toto priradenie neplatí alebo ho neviete potvrdiť, použite pôvodný postup obsluhy obrazovky. Nastavenie ParkSnow nemení konfiguráciu Custom, launcher, balík ani služby QEX. [Príručka 55BDL4650D, sekcie 5.7 a 6.1.3.3–4](https://www.documents.philips.com/assets/20241017/383fdc8875804d72a2e2b20c006c8e1a.pdf#page=53)

## ParkSnow → QEX

1. V administrácii sa prihláste ako **Admin** a otvorte **Obrazovka**. Začnite na adrese `127.0.0.1`, s ID monitora `1`. Ak SICP na loopbacku neodpovie, vyberte lokálnu IP adresu toho istého Android zariadenia. TCP port je `5000`. Zadajte skutočné ID monitora, ak je odlišné.
2. Vyberte **Načítať stav**. Čítanie zisťuje model, napájanie a zdroj. Android niekedy vykresľuje aplikáciu nad zdrojom Custom, takže hodnota Custom sama osebe nesvedčí o tom, ktorá aplikácia je viditeľná.
3. Na obrazovke ParkSnow vyberte **Povoliť jeden návrat na QEX** a potvrďte, že existujúci Custom patrí QEX. Vo webe obnovte povolenie a do dvoch minút zvoľte **Vrátiť sa na QEX**. Uložením nastavení, zastavením servera alebo prvým pokusom sa povolenie zruší.
4. ParkSnow pred zápisom vyžaduje odpoveď modelu `55BDL4650D` a zapnutý panel. Po ACK overí zdroj samostatným čítaním. Ak je potom okno ParkSnow stále aktívne, ParkSnow presunie iba svoju vlastnú úlohu na pozadie. Výsledok **Custom potvrdený** treba overiť pohľadom na QEX. Ak výsledok nie je jasný, použite fyzické **SOURCE → Custom**.

Pri odmietnutí, neplatnom rámci alebo neistom stave sa zápis automaticky neopakuje. QEX môže byť už v zdroji Custom a niektorý firmvér nemusí po opätovnom výbere znova otvoriť jeho aktivitu. SICP odpoveď nepreukazuje stav QEX, čas vysielania ani vykázanie reklamy.

## QEX → ParkSnow

Vo webe zvoľte **Vyžiadať prehrávanie ParkSnow**. Aplikácia odošle akčnú notifikáciu. Obsluha otvorí prehrávač výberom notifikácie. Ak Android TV notifikácie nezobrazuje alebo sú vypnuté, otvorte ParkSnow z ponuky aplikácií a zvoľte **Prehrať offline**. Tento postup používa bežnú používateľskú akciu Androidu. [Pravidlá spúšťania aktivít z pozadia](https://developer.android.com/guide/components/activities/secure-bal)

Pre 55BDL4650D sa vo verejne dostupných podkladoch nepodarilo overiť SICP príkaz na spustenie ľubovoľného Android balíka. Prepínanie oboma smermi bez obsluhy a automatické striedanie zostávajú blokované do overenia na reálnom firmvéri.

## Použité príkazy

Protokol používa dĺžku, ID monitora, skupinu 0, dáta a XOR všetkých predchádzajúcich bajtov. Používa sa adresovaný monitor a jediný povolený zápis. [Philips/TPV SICP v1.99, sekcie 2.2–2.4 a 3.3–3.4](https://www.exertis.nl/dynamic/media/1/documents/Drivers/The%20SICP%20Commands%20Document%20V1_99%2025%20May2017.pdf#page=9)

| Funkcia | Príkaz | Rámec pre monitor 1 |
| --- | --- | --- |
| Čítanie modelu | `0xA1`, parameter `0x00` | `06 01 00 A1 00 A6` |
| Čítanie napájania | `0x19` | `05 01 00 19 1D` |
| Čítanie zdroja | `0xAD` | `05 01 00 AD A9` |
| Výber Custom | `0xAC`, zdroj `0x18` | `09 01 00 AC 18 18 01 00 A5` |

Pri výbere Custom používa implementácia zhodné hodnoty oboch polí zdroja podľa textu §4.4.1.1. Ilustračný príklad v tom istom PDF má v druhom poli odlišný bajt. Výber oboch rovnakých hodnôt sa ešte musí potvrdiť na konkrétnom firmvéri. Parser kontroluje dĺžku, monitor, typ odpovede a XOR. Rozlišuje ACK, NACK a NAV. [Philips/TPV SICP v1.99, sekcie 4.1 a 4.4](https://www.exertis.nl/dynamic/media/1/documents/Drivers/The%20SICP%20Commands%20Document%20V1_99%2025%20May2017.pdf#page=17)

## REST API

Každá trasa vyžaduje HTTPS reláciu s rolou Admin.

| Metóda a cesta | Funkcia |
| --- | --- |
| `GET /api/v1/display` | Adresa, port, ID monitora, dostupné adresy tohto zariadenia a jednorazové povolenie |
| `PUT /api/v1/display` | Uloží JSON s `host` a `monitorId`. Prijme iba loopback alebo vlastnú IPv4 adresu zariadenia a ID 1 až 255 |
| `GET /api/v1/display/status` | Čítanie modelu, napájania a zdroja z SICP |
| `POST /api/v1/display/qex` | Spotrebuje miestne povolenie, vyberie Custom a skontroluje zdroj |
| `POST /api/v1/display/parksnow` | Pripraví notifikáciu s akciou otvoriť prehrávač |

## Záverečná skúška na obrazovke

V dohodnutom testovacom okne najprv odčítajte model a zdroj bez zápisu. Otvorte ParkSnow z ponuky aplikácií, povoľte jeden návrat, pošlite požiadavku a overte, že QEX naozaj prehráva. Zopakujte návrat cez ovládač. Overte, či sa počas QEX zobrazí akčná notifikácia a či ju ovládač dokáže otvoriť. Zaznamenajte firmvér, dobu zmeny, odpoveď SICP a to, čo je skutočne viditeľné. Ukončite skúšku so zdrojom **Custom** a overeným prehrávaním QEX.

## Overenie simuláciou

ARM64 TV emulátor komunikoval cez TCP s lokálnym simulátorom. Skúška cez Chrome a HTTPS API potvrdila čítanie stavu, odmietnutie Editora, jednorazové miestne povolenie, blokovanie iného modelu a vyhodnotenie NACK aj ACK s následným čítaním zdroja. Na samostatnom emulátore Android 17 výber skutočnej notifikácie otvoril prehrávač ParkSnow.

## Napájanie – pripravené na záverečný test

Príkaz Set Power je `0x18`, parameter `0x01` vypnutie a `0x02` zapnutie. Pre monitor 1 sú rámce `06 01 00 18 01 1E` a `06 01 00 18 02 1D`. Význam je overený v [SICP v1.99, §4.1.3, strana 13](https://www.exertis.nl/dynamic/media/1/documents/Drivers/The%20SICP%20Commands%20Document%20V1_99%2025%20May2017.pdf#page=13).

Na TV treba samostatne povoliť **jeden príkaz napájania** na dve minúty. Admin potom obnoví povolenie vo webe a potvrdí zapnutie/vypnutie. API `POST /api/v1/display/power/on` alebo `/off` kontroluje model pred zápisom, po ACK číta napájanie. Výpadok TCP po vypnutí znamená nepotvrdený stav, nie úspešne overené vypnutie; zápis sa neopakuje. Povolenie sa spotrebuje aj pri chybe a zruší uložením SICP konfigurácie, obnovou zálohy či zastavením servera.

Ovládanie bolo pripravené a overované simuláciou, nie na fyzickom paneli. Vypnutie môže prerušiť QEX aj interný Android/server. Zapnutie z toho istého APK nebude fungovať, ak Android a jeho sieťové služby v pohotovostnom režime nebežia. Pri záverečnom teste musí byť dostupný fyzický ovládač. Nastavenia úsporných režimov sa automaticky nemenia.
