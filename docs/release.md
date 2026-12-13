# Podpísané vydanie pre Philips

Prvé distribučné vydanie: **1.0.0**, `versionCode 2`, package `sk.parksnow.signage`.
APK `parksnow-2.apk` je podpísané trvalým distribučným certifikátom, nie vývojovým debug kľúčom. Neobsahuje používateľské účty, PIN ani médiá z emulátora.

## Trvalý podpis

Na vývojovom Macu sú súkromné súbory v `~/.android/parksnow-signage/`:

- `release-signing.p12`: RSA 3072-bit PKCS12 kľúč, alias `parksnow-signage`, platnosť 10 000 dní od vytvorenia.
- `signing.json`: cesta, alias a náhodne vytvorené heslá. Číta ho iba lokálny build skript.

Adresár má práva 0700, oba súbory 0600. Nie sú v repozitári, APK ani priečinku na distribúciu. **Zálohujte celý tento adresár na bezpečné šifrované úložisko mimo Macu.** Pri strate kľúča nebude možné vydať aktualizáciu zachovávajúcu existujúcu inštaláciu. Skript kľúč nikdy automaticky nevytvára ani nemení. Neposielajte tieto súbory do GitHubu, chatu ani spolu s APK.

Verejný SHA-256 odtlačok podpisového certifikátu: `f4c00c8d51b7e7f2a9227c74a8b66882e88256715ee48d9796cffad746d233fb`. Build skript ho kontroluje, aby omylom nevzniklo vydanie s iným kľúčom.

## Ďalšie vydania

Z koreňa projektu:

```sh
sh scripts/prepare-release.sh 3 1.0.1
```

Každé vydanie musí mať vyšší versionCode a ten istý podpis. Skript načíta súkromnú konfiguráciu, zostaví release bez Gradle configuration cache, overí podpis, Android 11 podpisovú kompatibilitu, package, verziu, ARM64 a vypnutý debugging. Výsledok, SHA-256 a verejné údaje certifikátu uloží do ignorovaného `release-artifacts/VERSION_NAME/`. Rozdielne APK už exportovanej verzie odmietne prepísať. Nepublikuje automaticky nič na internet.

Iný počítač môže použiť `PARKSNOW_SIGNING_CONFIG` s cestou k súkromnému JSON alebo všetky štyri premenné `PARKSNOW_KEYSTORE`, `PARKSNOW_KEY_ALIAS`, `PARKSNOW_STORE_PASSWORD`, `PARKSNOW_KEY_PASSWORD`. Heslá nevkladajte do príkazov ukladaných do shell histórie. Build vyžaduje Android Studio JBR, SDK build-tools 36.0.0 a závislosti projektu.

## Prvá inštalácia na Philips

1. Skopírujte iba `parksnow-2.apk` na USB alebo do interného úložiska Philipsu. Cez správcu súborov otvorte APK a potvrďte štandardnú inštaláciu Androidu; ak treba, povoľte inštaláciu z tohto zdroja.
2. Otvorte ParkSnow Signage. Zvoľte vlastný štvorciferný PIN a zopakujte ho. PIN odomyká miestne nastavenia TV; webový účet má samostatné heslo.
3. V nastaveniach TV zistite IP adresu a prvotný webový nastavovací kód. Z počítača v rovnakej LAN/VPN otvorte `https://IP_ADRESA:8090`. Porovnajte odtlačok TLS certifikátu s TV a vytvorte vlastný účet. Pre fyzický Philips netreba ADB forwarding.
4. Nahrajte skúšobné video a overte aspoň dve celé slučky, obraz, zvuk, web počas prehrávania a návrat do QEX. Až potom naplňte bežný obsah. Automatický štart, 4K a súbeh s ArtemisOne musia byť overené na konkrétnom Philips hardvéri.

Inštalácia nemení QEX, zdroj Custom, launcher ani Device Owner. Release APK môže nahradiť iba ParkSnow s rovnakým podpisom. Ak už je na TV starý **debug ParkSnow**, Android aktualizáciu odmietne. Neodinštalujte ho bez prípravy zálohy: odinštalovanie vymaže jeho miestne dáta. QEX sa neodinštalúva nikdy.

APK podpis a HTTPS certifikát webového servera sú rozdielne certifikáty: podpis APK je spoločný pre budúce vydania, TLS certifikát vzniká samostatne na každej TV.

## Overenie prvého vydania

- Zostavenie podpísaného APK, kryptografický podpis aj podpisové pravidlá API 30 prešli. minSdk je 26, APK obsahuje ARM64 aj ARMv7, debugging je vypnutý.
- 30 jednotkových testov prešlo bez chyby a release lint prešiel.
- Čistý samostatný Android TV ARM64 emulátor (API 36): inštalácia, prvotné nastavenie PIN-u, opätovné zamknutie/odomknutie, automatický server, webový setup/prihlásenie, odmietnutie neprihláseného API a upload a opakované prehrávanie testovacieho H.264 videa (prechody 13 → 16, počet snímok 629 → 749, bez zaseknutí a obnovy prehrávača).
- Pôvodný interný optimalizovaný release spadol pri štarte s IllegalAccessError v Kotlin collections. Pre distribúciu je R8 optimalizácia vypnutá; opravený release sa overoval priamo ako release, bez debuggeru. APK má približne 12,6 MB. Optimalizáciu možno znova zapnúť až po samostatnom úspešnom runtime teste.
- Opätovná inštalácia toho istého podpísaného APK zachovala účet, médiá a PIN; prehrávanie sa znova spustilo a nastavenia zostali zamknuté. Toto overenie používalo ADB inštaláciu, nie samoaktualizáciu cez PackageInstaller.
- Philips, Android 11 runtime, reálny 4K výkon a súbeh s ArtemisOne zatiaľ neboli overené. Test podpisu pre API 30 nie je testom celého behu aplikácie na Android 11.

## Aktualizácia 1.0.1 (versionCode 3)

Nastavovací kód prvého webového účtu má teraz šesť náhodných číslic namiesto 43-znakového reťazca. Na TV je veľký číselný údaj v skupinách `123 456`; web prijme číslice s medzerou aj bez nej a zobrazí ich pri písaní. Platnosť zostáva 15 minút od spustenia servera, kód je jednorazový a API zachováva limity pokusov. Relácie naďalej používajú plné 256-bitové tokeny. PIN TV a heslá existujúcich účtov sa nemenia.

`parksnow-3.apk` má rovnaký trvalý podpis ako 1.0.0. Nainštalujte ho ako aktualizáciu bez odinštalovania ParkSnow a bez vymazania dát. Potom otvorte nastavenia TV → Webová administrácia → Zobraziť kód nastavenia. Obnovte webovú stránku a použite nový šesťmiestny kód. Ak účet už existuje, nastavovací kód sa nepýta; použite svoje meno a heslo. Ak kód vyprší, zastavte a znova spustite lokálny server.

Testy: 32 jednotkových testov, release lint, štyri instrumentačné testy (prvotné nastavenie, vedúce nuly/medzery, nesprávny kód, jednorazovosť, expirácia, limit pokusov a regresia zmeny hesla). Kryptografický podpis je zhodný s prvým vydaním.

Reálne overenie 1.0.1 na izolovanom ARM64 TV emulátore: aktualizácia zachovala účet a zamknutý PIN. Čistá inštalácia zobrazila veľký kód v skupinách po troch. Mobilný Chrome overil nesprávny aj správny kód, vytvorenie Admina a následné prihlásenie po obnovení stránky bez požiadavky na kód. Bez JavaScript výnimiek.

## Aktualizácia 1.0.2 (versionCode 4) – overovanie videí

Pri hlásení, že Philips prijíma fotografie, ale odmieta všetky videá, sa našla krehká kontrola `MediaMetadataRetriever`: vyžadovala presné `HAS_VIDEO=yes`, MIME `video/mp4` a kladnú dĺžku. Tieto tri metadáta už nerozhodujú o prijatí videa. Kontrola používa úplnosť top-level MP4 blokov a `MediaExtractor` s prítomnou obrazovou stopou a vzorkou. Neprehráva ani nedekóduje celé video pri nahrávaní a nezaručuje bezchybnosť každej snímky.

Súkromný súbor aplikácia otvára sama a do systémových multimediálnych API posiela deskriptor s explicitným rozsahom. Rovnaký postup používajú údaje o médiu a generovanie náhľadov. Dokumentácia Androidu popisuje [otváranie súboru cez deskriptor v MediaExtractor](https://developer.android.com/reference/android/media/MediaExtractor#setDataSource(java.io.FileDescriptor,long,long)) a [MediaMetadataRetriever](https://developer.android.com/reference/android/media/MediaMetadataRetriever#setDataSource(java.io.FileDescriptor,long,long)).

Zachované sú streamovanie, rezerva úložiska, dočasné `.part` súbory a atomické publikovanie. Neúplný prenos a neúplný MP4 kontajner sa odmietajú. Samotný zvuk má presnú chybu `video_track_missing`; zlyhanie systémového overovania má `video_inspection_failed` a stručný záznam v diagnostike bez názvov súborov alebo citlivých údajov. Táto chyba už netvrdí, že súbor musí byť poškodený.

Testovacie videá HEVC 4K (dve modré snímky) a AAC tón sú generované lokálne cez FFmpeg a sú iba v androidTest assets, nie v distribučnom APK. Ich účel je test formátu a uploadu, nie meranie reálneho 4K výkonu.

Philips ani pôvodné odmietnuté súbory `napoje.mp4` neboli pri vývoji dostupné na diagnostiku. Zmena odstraňuje identifikované problémy kompatibility; vyriešenie konkrétneho hlásenia musí potvrdiť opakované nahratie na fyzickej TV.

Overenie 1.0.2: 34 jednotkových a 9 Android instrumentačných testov bez chyby, release lint prešiel. Na izolovanom ARM64 TV emulátore prešla aktualizácia s uchovaním účtu a PIN-u. Chrome nahral tri videá (H.264 fixture, reálne 4,4 MB H.264 video a 3840 × 2160 HEVC fixture), všetky odpovede boli HTTP 201, bez JS výnimiek. SHA-256 všetkých troch stiahnutých súborov sa zhodoval s originálmi.

## Aktualizácia 1.0.3 (versionCode 5) – obnova zabudnutého hesla

Podpísané APK `parksnow-5.apk` aktualizuje existujúci ParkSnow bez odinštalovania. Pridáva lokálne vydanie jednorazového kódu obnovy pre vybraného Admina za existujúcim PIN-om TV a vo webe tlačidlo **Zabudnuté heslo**. Postup a limity sú v [dokumentácii API](local-api.md#zabudnuté-webové-heslo-od-103). Médiá, PIN, ostatné účty a nastavenia sa nemenia. Pri obnove sa nahradí iba hash hesla vybraného Admina a zrušia sa doterajšie webové relácie.

Overenie 1.0.3: 37 jednotkových testov, 5 Android testov autentifikácie a release lint prešli. Na podpísanej aktualizácii v izolovanom ARM64 emulátore bola obnova nedostupná za zamknutým PIN-om; po odomknutí vznikol kód pre existujúceho Admina. Chrome obnovil heslo bez znalosti starého, následné prihlásenie novým heslom prešlo a všetky tri existujúce médiá zostali prítomné.

## Publikovanie cez GitHub Releases

GitHub CLI je na vývojovom Macu nainštalovaný. Pred prvým publikovaním sa treba prihlásiť do vlastného GitHub účtu a vytvoriť verejný repozitár. Stav prihlásenia overí `gh auth status`; súkromné prihlasovacie údaje nepatria do projektu ani APK. Podpisovanie ostáva na Macu, GitHub nedostáva distribučný kľúč.

`scripts/publish-release.py` používa pripravené APK a poznámky `docs/releases/VERSION.md`. Overí SHA-256, trvalý podpis, pravidlá podpisu Android 11, package, verziu, ARM64 a vypnutý debugging. Pred nahrávaním vyžaduje verejný repozitár s oprávnením zápisu a existujúci tag `vVERSION`. Tag musí označovať zdrojový commit daného APK; skript tag automaticky nevytvára. Publikované vydanie ani odlišný súbor nikdy neprepisuje.

```sh
# Bez kontaktovania GitHubu:
python3 scripts/publish-release.py VLASTNIK/REPOZITAR 5 1.0.3 --check-only

# Po prihlásení, vytvorení repozitára a odoslaní príslušného tagu:
python3 scripts/publish-release.py VLASTNIK/REPOZITAR 5 1.0.3

# Zverejniť overený draft:
python3 scripts/publish-release.py VLASTNIK/REPOZITAR 5 1.0.3 --publish
```

Bez `--publish` zostane vydanie draftom, ktorý TV nevidí. Skript nahrá iba APK a jeho kontrolný súčet, porovná veľkosť a GitHubom vypočítaný SHA-256 digest oboch súborov a až potom dovolí publikovanie. Pre beta vydanie použite `--beta` pri vytvorení aj publikovaní; zostáva označené prerelease a neoznačí sa ako Latest. Pri prerušení uploadu možno znova spustiť rovnaký príkaz, pokiaľ existujúce súbory a poznámky presne zodpovedajú lokálnym.

Na TV s vydaním 1.0.2 už aktualizačný mechanizmus existuje. Vo webovej administrácii Admin nastaví **Nastavenia → Aktualizácie → Repozitár** na `VLASTNIK/REPOZITAR`, uloží Stable, skontroluje aktualizácie a stiahne vydanie. Nasleduje žiadosť o inštaláciu a podporované systémové potvrdenie na TV. Pri zabudnutom webovom hesle vo verzii pred 1.0.3 môže byť na zavedenie obnovy hesla ešte potrebná jednorazová aktualizácia cez USB. Prihlásenie sa neobchádza.

Referencie: [GitHub CLI release create](https://cli.github.com/manual/gh_release_create), [GitHub release asset digest](https://docs.github.com/en/rest/releases/assets).

## Aktualizácia 1.0.4 (versionCode 6) – používatelia Admin a Editor

Správa účtov je dostupná priamo v bočnom menu **Používatelia** pre Admina. Obsahuje popis oboch rolí, zoznam účtov, označenie vlastného účtu a formulár vytvorenia s predvolenou rolou Editor a potvrdením hesla. Zachováva existujúce API a uložené účty. Nepridáva závislosti ani prácu na pozadí. Podrobnosti sú v [poznámkach vydania](releases/1.0.4.md).

Overenie: 37 jednotkových testov, release lint a štyri instrumentačné testy (vytváranie oboch rolí a ich prihlásenie, duplicitné/neplatné účty, trvalosť účtov, zmena hesla, zakázané operácie Editora, ochrana vlastného/posledného Admina a zrušenie relácií odstráneného účtu) prešli. Na izolovanom ARM64 TV emulátore prešla podpísaná aktualizácia 1.0.3 → 1.0.4 so zachovaním účtu, zamknutého PIN-u a troch médií. Chrome overil vytvorenie oboch rolí, nesúhlas hesiel, prihlásenie oboch nových používateľov, nedostupnosť správy účtov Editorovi, SK/EN a desktop/mobile bez JavaScript výnimiek. Inštalácia v teste prebehla cez ADB; potvrdenie aktualizácie cez PackageInstaller na fyzickom Philipse tento test nenahrádza.

## Aktualizácia 1.0.5 (versionCode 7) – prihlásenie po refreshi

Web zachováva náhodný token v sessionStorage karty. Po obnovení načíta identitu a rolu z nového chráneného endpointu `/api/v1/auth/session`; neobnovuje rolu z lokálnych údajov. Odhlásenie a 401 odstránia uložený token, zmena hesla ho nahradí. Limity platnosti ani serverové rušenie relácií sa nemenia. Heslo sa neukladá.

Prešlo 37 jednotkových testov, 8 Android testov autentifikácie a release lint. Podpísaná aktualizácia 1.0.4 → 1.0.5 na izolovanom ARM64 TV emulátore zachovala existujúci účet, PIN a tri médiá. Chrome overil obnovenie stránky pre Admina aj Editora so správnou rolou a sekciou, odhlásenie pretrvávajúce po refreshi, odmietnutie neplatného tokenu a zmenu hesla so zrušením starého a obnovením nového tokenu. Bez JavaScript výnimiek. Expirácia po 30 minútach nečinnosti a absolútnych ôsmich hodinách bola overená s riadeným časom v Android testoch. Test aktualizácie používal ADB, nie fyzický Philips PackageInstaller.
