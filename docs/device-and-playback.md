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

Nastavenia: `name`, `port`, `boot`, `imageSeconds`, `mediaLimitMiB`, `reserveMiB`, `muted`. Čísla sú celé čísla, prepínače JSON boolean. Odpoveď môže obsahovať informačné polia `activePort`, `restartForPort`, `mediaUsedBytes`, `freeBytes`.


Staré šifrované zálohy doplnia nové nastavenia bezpečnými predvolenými hodnotami. Nové zálohy zahŕňajú aj hodiny. Odstránené nastavenia striedania sa zo starých záloh ignorujú.

Staré polia `clockEnabled`, `clockSeconds`, `clockEvery` zostávajú iba pre čítanie starých konfigurácií; web ich už neponúka. Na pridávanie hodín používajte `POST /api/v1/media/clock`.

## PIN lokálnych nastavení na TV

Pri prvom otvorení aplikácie si obsluha zvolí vlastný štvormiestny číselný PIN a zopakuje ho. Po aktualizácii verzie, ktorá ešte PIN nemala, sa táto voľba zobrazí tiež iba raz. Nie je nastavený žiadny univerzálny PIN. Následné otvorenie nastavení zobrazí iba text „Nastavenia sú zamknuté“ a jedno maskované pole PIN — bez loga, mena účtu či webového nastavovacieho kódu. Po štvrtej číslici sa PIN overí automaticky. Späť po nastavení PIN-u vráti prehrávanie.

PIN je nezávislý od webových účtov Admin/Editor. Webové prihlasovanie, prvotný webový nastavovací kód a roly zostávajú nezmenené. Webový nastavovací kód je dostupný v odomknutých TV nastaveniach administrácie.

Ukladá sa iba náhodná soľ a PBKDF2-HMAC-SHA256 hash (600 000 iterácií), nie čitateľný PIN. Po piatich nesprávnych pokusoch sa overovanie zablokuje na päť minút. Počítadlo aj koniec blokácie sa ukladajú atomicky a prežijú znovuotvorenie aj reštart procesu. Poškodené úložisko neotvorí nastavenia ani voľbu nového PIN-u. Výpočet hashu beží mimo UI vlákna.

PIN je uložený v súkromnom `no_backup/tv-settings-pin-v1.json`. Bežná aktualizácia APK ho zachová. Export/obnova webovej konfigurácie ho nemenia ani neobnovujú; rovnako sa neprenáša systémovou zálohou na nové zariadenie. Android systémové zálohovanie ostatných povolených dát zostáva zapnuté. Odomknutie je iba v pamäti: odchod z Activity, uspatie s pozastavením, recreate a nový požiadavok na nastavenia ho zrušia.

Server sa pri bežnom spustení zapne automaticky. Prvé otvorenie počká s prehrávaním na vytvorenie PIN-u; ďalšie spustenia prehrávajú automaticky bez zadávania PIN-u. Lokálne otvorenie aplikácie stále ukončí prekrytie ako núdzový návrat. PIN chráni nastavenia ParkSnow, nie celý Android ani konfiguráciu QEX.
