# Zariadenie a prehrávanie

## Webové nastavenia

Admin otvorí **Nastavenia → Zariadenie a prehrávanie**. Nastaví názov, port HTTPS (1024–65535), spustenie po štarte Androidu, zvuk, predvolenú dĺžku obrázkov a limity úložiska. Názov a zvuk sa prejavia za behu. Predvolená dĺžka obrázkov sa použije na položky bez vlastnej dĺžky pri najbližšej hranici média. Zmena portu platí až po opätovnom spustení servera, takže uloženie nastavení nezruší aktuálne pripojenie. Automatický štart stále podlieha oprávneniam a obmedzeniam Androidu; nemení launcher ani zdroj Custom.

Predvolený limit médií je 16384 MiB, rezerva 2048 MiB. Rozsah limitu je 256–262144 MiB a rezervy 512–65536 MiB. Upload kontroluje oba limity pred prenosom aj počas kopírovania. Limit menší než existujúca knižnica sa odmietne. Zmenou limitov sa súbory nikdy automaticky nemažú. Vyššia rezerva, než je voľné miesto, zablokuje ďalšie nahrávanie a zachová existujúce prehrávanie.

## Ovládanie

Tlačidlá **Predchádzajúca, Nasledujúca, Pozastaviť, Pokračovať** sú v pláne aj prehľade. Ovládajú iba existujúci prehrávač médií s aktívnym oknom. Počas oznamu alebo pri QEX/inom programe vrátia zrozumiteľnú chybu. Neotvárajú aktivitu, nemenia zdroj a neobchádzajú Android. Editor ich môže používať, systémové nastavenia sú len pre Admina.

Poloha média sa ukladá každých 15 sekúnd, pri ručnom ovládaní a odchode z prehrávača. Pri ďalšom otvorení sa obnoví, ak je médium stále v aktuálnom pláne. Pri prudkom výpadku môže chýbať posledný interval alebo zápis, ktorý Android ešte nedokončil. Chybné médiá sa preskočia; po 60 sekundách sa skúsi ich opätovné zaradenie. Neúspech prehrávača nikdy automaticky nepreberá obrazovku od iného systému.

## Hodiny

**Hodiny** pridajte cez **Pridať obsah → Hodiny** s dĺžkou 1–300 sekúnd. Sú bežnou položkou spoločného poradia videí, obrázkov a hodín; presúvajú sa, vypínajú a plánujú rovnako ako médiá. Doterajšie zapnuté periodické vkladanie sa jednorazovo prevedie na jednu položku na konci plánu. Hodiny fungujú bez internetu. Pri prázdnom pláne zostávajú záložnou obrazovkou; mimoriadne oznamy majú prednosť.

## API

Všetky trasy vyžadujú HTTPS a `Authorization: Bearer …`.

| Trasa | Rola | Význam |
| --- | --- | --- |
| `GET /api/v1/settings` | Admin | Konfigurácia, aktívny port, využitie knižnice a voľné miesto |
| `PUT /api/v1/settings` | Admin | Nastavenia; všetky hodnoty sa validujú pred zápisom |
| `GET /api/v1/player` | Admin/Editor | Pozorovaný stav vlastného prehrávača |
| `POST /api/v1/player` | Admin/Editor | `{"command":"previous|next|pause|resume"}`; jedna z uvedených hodnôt |
| `POST /api/v1/auth/password` | Prihlásený účet | `currentPassword`, `newPassword`; zneplatní staré relácie a vráti novú |
| `GET /api/v1/rotation` | Admin | Uložený podiel a výpočet plánovaného slotu |
| `PUT /api/v1/rotation` | Admin | Uloženie vypnutého plánu; pokus o `enabled:true` vráti 409 |

Nastavenia: `name`, `port`, `boot`, `imageSeconds`, `mediaLimitMiB`, `reserveMiB`, `muted`. Čísla sú celé čísla, prepínače JSON boolean. Odpoveď môže obsahovať informačné polia `activePort`, `restartForPort`, `mediaUsedBytes`, `freeBytes`.

Podiel: `enabled:false`, `parksnowPercent` 0–100, `cycleMinutes` 5–1440, `days` 1–7, `start` a `end` HH:mm. Prvý slot cyklu patrí ParkSnow, druhý QEX. Cyklus začína na začiatku denného okna, nočný interval patrí ku dňu začiatku. Počíta sa reálne uplynutý čas v časovom pásme zariadenia. Výpočet nie je evidenciou vysielania. `qexObservedSeconds` je null, nie vymyslená nula. Zapnutie striedania nie je dostupné, pretože návrat z QEX zatiaľ vyžaduje používateľskú akciu.

Staré šifrované zálohy doplnia nové nastavenia bezpečnými predvolenými hodnotami. Nové zálohy zahŕňajú aj hodiny a vypnutý plán podielov.

Staré polia `clockEnabled`, `clockSeconds`, `clockEvery` zostávajú iba pre čítanie starých konfigurácií; web ich už neponúka. Na pridávanie hodín používajte `POST /api/v1/media/clock`.

## Ochrana lokálnych nastavení na TV

Po vytvorení prvého účtu sú lokálne nastavenia prístupné len po zadaní mena a hesla existujúceho Admina. Editor ani nesprávne heslo prístup neposkytnú. Používa sa rovnaké hashovanie hesiel ako pre web, výpočet beží mimo UI vlákna a lokálne pokusy sú obmedzené na 8 za 5 minút v rámci procesu. Reštart obrazovky formulára tento limit nevymaže.

Odomknutie sa neukladá. Odchod z Activity, uspatie s pozastavením Activity, opätovné vytvorenie obrazovky a nový požiadavok na nastavenia vyžadujú nové prihlásenie. Zmena jazyka tiež vytvorí novú Activity a uzamkne ju. Počas otvorenej odomknutej obrazovky sa nevyžaduje heslo pre každé jednotlivé tlačidlo.

Pred založením prvého Admina sa zobrazí len úvodný prístup do webu a nastavovací kód; samotné nastavenia nie sú prístupné. Po založení účtu cez web sa TV formulár prepne na prihlásenie. Poškodené úložisko účtov sa nepovažuje za nové zariadenie a nastavenia neodomkne.

Spustenie prehrávania a odchod ostávajú dostupné aj zo zamknutej obrazovky. Automatické prehrávanie a server nevyžadujú interaktívne prihlásenie. Ide o ochranu nastavení ParkSnow, nie uzamknutie celého Androidu alebo zásah do QEX. Núdzové vypnutie prekrytia otvorením lokálnej aplikácie zostáva zachované.
