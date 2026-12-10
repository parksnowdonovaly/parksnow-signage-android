# Aktualizácie, záloha a diagnostika

V administrácii otvorte **Nastavenia → Aktualizácie / Záloha a obnova / Diagnostika**. Všetky trasy `/api/v1/maintenance/` vyžadujú rolu Admin. Editor nemá prístup k exportu účtov, obnove ani aktualizáciám. Všetky webové závislosti sú lokálne v APK.

## Záloha a obnova

Export vyžaduje vlastné heslo s 12–128 znakmi. Používa AES-256-GCM a PBKDF2-HMAC-SHA256 so 600 000 iteráciami, náhodnou soľou a nonce. Záloha obsahuje účty vrátane hashov hesiel, metadáta médií, program, harmonogramy, oznamy, port, automatické spúšťanie, jazyk TV, parametre Philips pripojenia a zdroj aktualizácií. Neobsahuje videá, obrázky, relácie ani privátny TLS kľúč zariadenia. Heslo zálohy sa neukladá. HTTP požiadavky s heslom sa nelogujú.

Obnova overí formát, verziu schémy, účty vrátane existencie Admina, rozsahy hodnôt, identifikátory a prítomnosť médií odkazovaných programom. Nepodporovaná schéma sa odmietne. Ak importujete zálohu do iného zariadenia, najprv potrebujete rovnaké médiá s ich identifikátormi. Táto funkcia je primárne konfigurácia/recovery existujúceho zariadenia, nie kopírovanie multimediálnej knižnice.

Pred obnovou aj pred odovzdaním APK PackageInstalleru sa do súkromného adresára uloží posledná predchádzajúca konfigurácia. V rozhraní ju možno exportovať šifrovane vlastným heslom. Lokálna recovery kópia je chránená Android sandboxom a obsahuje hashe, nie heslá v otvorenom tvare. Uchováva sa jedna predchádzajúca kópia. Médiá sa pri obnove nemažú.

Obnova používa zdieľaný zámok metadát a perzistentný transakčný záznam. Pri prerušení procesu ho Application dokončí pred spustením komponentov. Pri bežnej chybe zápisu sa obnoví predchádzajúci stav. Po obnove sa ukončia webové relácie. Port a nastavenia platné pri spustení sa uplatnia pri ďalšom spustení služby/aplikácie. Prehrávač načíta obsah bežným mechanizmom obnovy programu.

## Aktualizácie

GitHub repozitár zatiaľ nie je vytvorený. Zdroj zostáva prázdny a kontrola upozorní na chýbajúce nastavenie. Keď bude existovať verejný repozitár, zadajte `vlastnik/repozitar`. Token ani platený server nie sú potrebné. Kontrola je manuálna, bez prístupu na internet pri bežnom prehrávaní.

- Stable vyberá publikované vydania bez príznaku prerelease. Beta zahŕňa aj prerelease.
- Z najnovších 100 vydaní sa vyberá najvyššie `versionCode` väčšie než nainštalované. Súbor musí mať názov `parksnow-VERSION_CODE.apk`, napríklad `parksnow-2.apk`, a GitHubom poskytovaný SHA-256 `digest`.
- Sťahovanie povoľuje iba HTTPS na explicitných GitHub hostoch, najviac päť presmerovaní. APK má limit 300 MiB. Kopíruje sa po 64 KiB do dočasného súboru s rezervou úložiska. Prerušená časť sa pri ďalšom štarte zahodí.
- Po stiahnutí sa overí presná veľkosť, SHA-256, kryptografický podpis cez Android apksig, rovnaká sada podpisových certifikátov ako nainštalovaná aplikácia, package name, vyšší versionCode a kompatibilné minSdk. Rotácia podpisového kľúča sa zatiaľ nepovoľuje.
- Overený súbor sa atomicky premenuje. Pred inštaláciou sa celý overí znovu a vytvorí sa záloha konfigurácie.
- Webová požiadavka pripraví notifikáciu. Na TV je vždy dostupné **Nastavenia → Aktualizácie → Otvoriť inštaláciu**. Aplikácia sa sama nevynucuje nad QEX.
- Android musí povoliť inštalácie z tohto zdroja a potvrdiť PackageInstaller. `STATUS_PENDING_USER_ACTION` vedie na systémové potvrdenie, nie na tichú inštaláciu. Odmietnutie, chyby a prerušenie sú zaznamenané. Predchádzajúca aplikácia a jej dáta ostávajú pri neúspešnej systémovej inštalácii zachované.
- Automatický downgrade nie je súčasťou recovery. Náprava chybnej publikovanej verzie musí mať vyšší versionCode a rovnaký podpis. Záloha konfigurácie zostáva dostupná.

Po výmene balíka prijímač MY_PACKAGE_REPLACED obnoví server, ak už bola aplikácia prvýkrát spustená. Prehrávač sa týmto prijímačom nevynucuje nad QEX.

APK aktualizácia nenahrádza súbory v súkromných dátach aplikácie. Súčasná konfigurácia používa JSON a SharedPreferences. Schéma zálohy je explicitne verzovaná; neexistuje deštruktívna databázová migrácia. Pri budúcich zmenách schémy treba doplniť migráciu a regresné testy.

### Príprava vydania

Použite trvalý distribučný podpisový kľúč mimo repozitára. Nastavte premenné `PARKSNOW_KEYSTORE`, `PARKSNOW_STORE_PASSWORD`, `PARKSNOW_KEY_ALIAS`, `PARKSNOW_KEY_PASSWORD` a spustite `sh scripts/prepare-release.sh 2 1.1.0`. Skript vytvorí APK a kontrolný súčet v ignorovanom `release-artifacts/`. Publikovanie nie je automatické. Súčasný debug build možno aktualizovať iba rovnakým debug podpisom; distribučné vydania musia od prvej inštalácie používať jeden trvalý kľúč. Žiadny distribučný kľúč sa týmto vývojom nevytvoril ani nepublikoval.

[GitHub Releases API](https://docs.github.com/en/rest/releases/releases), [digest a stiahnutie assetu](https://docs.github.com/en/rest/releases/assets), [PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller.Session), [apksig](https://android.googlesource.com/platform/tools/apksig/).

### Budúce samostatné webové aktualizácie

Server načítava frontend cez izolovaný mapový adaptér `AdminAsset`; dnes používa iba zabalené assets. Budúci adaptér musí akceptovať podpis manifestu, kompatibilnú verziu API, striktný zoznam ciest, veľkostné limity, atomickú aktiváciu a fallback na assets v APK. Sťahovanie alebo vykonávanie samostatných webových aktualizácií dnes nie je povolené.

## Diagnostika

Zobrazuje verziu, model, Android SDK, dobu behu zariadenia, pamäť, úložisko, rozlíšenie, lokálne IPv4 adresy, focus prehrávača a poslednú chybu Media3. Údaj o focuse nepredstavuje overený reklamný čas. QEX sa vykazuje ako neznámy.

Administrácia navyše zobrazuje:

- [Živý stav prehrávača](playback-health.md): aktívne dekodéry, formát, vykreslené/zahodené snímky a počty zaseknutí/obnovy. Malý endpoint sa načítava každé 2 sekundy iba pri otvorenej a viditeľnej diagnostike.
- Predvolenú sieť, rozhranie, IPv4/IPv6 adresy, DNS, predvolenú bránu, Wi-Fi/Ethernet/VPN, stav overenia internetu a účtované pripojenie. Ide o čítanie stavu Androidu; bez pingov, skenovania alebo závislosti od internetu. Chýbajúca predvolená sieť neznamená, že je nedostupné každé lokálne rozhranie.
- H.264/H.265 dekodéry a nimi deklarované 1080p60, 4K30 a 4K60. Hardvérový príznak hlási výrobca od API 29; na staršom Androide sa uvádza neznámy. Toto nie je meranie plynulosti ani potvrdenie kompatibility konkrétneho videa.
- Počet mediálnych súborov, využitie limitu, rezervu, voľné miesto a nedokončené uploady. Hodiny nemajú mediálny súbor, preto sa do počtu súborov ani bajtov nezapočítavajú.
- Najnovších 250 udalostí s vyhľadávaním a filtrom chýb/upozornení. Sieť, deklarované možnosti dekodérov, úložisko a logy načíta otvorenie stránky alebo tlačidlo Obnoviť diagnostiku; automaticky sa obnovuje iba malý panel aktuálneho prehrávača.

Čistenie odstraňuje iba súbory `media/import-*.part`. Pri aktívnom uploade vráti `409 upload_busy`, bez čakania na koniec veľkého súboru a bez mazania. Rovnaké čistenie prebehne mimo hlavného vlákna po štarte aplikácie a pred ďalším importom. Publikované médiá, účty, QEX a konfigurácia zostávajú nedotknuté. Po chybe mazania odpoveď obsahuje počet neodstránených súborov.

Použité rozhrania: [ConnectivityManager](https://developer.android.com/reference/android/net/ConnectivityManager), [MediaCodecInfo](https://developer.android.com/reference/android/media/MediaCodecInfo), [VideoCapabilities](https://developer.android.com/reference/android/media/MediaCodecInfo.VideoCapabilities). Nové oprávnenie `ACCESS_NETWORK_STATE` slúži iba na čítanie sieťového stavu.

Export obsahuje rovnaké údaje, sieť, dekodéry, stav úložiska a štruktúrované prevádzkové udalosti. Logy sa zapisujú mimo prehrávacieho vlákna, front má 128 položiek a rotácia najviac 4 × 256 KiB. Pri nedostatku miesta sa logovanie vynechá. Nezbiera sa logcat iných aplikácií, telá požiadaviek, prihlasovacie údaje, setup kódy ani session tokeny. Nevykonáva sa ľubovoľný ping/shell alebo skenovanie siete.

## REST API

| Metóda | Cesta za `/api/v1/maintenance/` | Význam |
| --- | --- | --- |
| GET | `diagnostics` | Stav zariadenia |
| GET | `diagnostics/details` | Sieť, deklarované dekodéry vrátane limitu inštancií, úložisko a pole `playback`; iba čítanie |
| GET | `diagnostics/playback` | Posledná vzorka prehrávača: dekodéry, snímky, stav, zaseknutia a obnova; iba Admin |
| GET | `diagnostics/logs` | Najnovších 250 udalostí, najnovšie prvé; `total` a `limit` |
| GET | `diagnostics/export` | Stav, podrobná diagnostika a všetky zachované rotované logy |
| POST | `storage/cleanup` | Vyčistí iba nedokončené uploady; `removedFiles`, `freedBytes`, `failedFiles`; `409 upload_busy` pri aktívnom nahrávaní |
| POST | `backup` | JSON `{password, recovery?: boolean}`, odpoveď je šifrovaná záloha |
| GET | `backup/status` | Dostupnosť predchádzajúcej konfigurácie |
| POST | `restore` | JSON `{password, backup}`, po úspechu zaniknú relácie |
| GET | `updates` | Nastavenie, verzia, stav operácie, percentá a changelog |
| PUT | `updates/config` | JSON `{repository, channel}` |
| POST | `updates/check` | Asynchrónna kontrola vydaní |
| POST | `updates/download` | Asynchrónne stiahnutie a overenie |
| POST | `updates/install` | Žiadosť o lokálne potvrdenie |

## Overenie 7. decembra 2026

- Debug aj release build a Android lint prešli. Release artifact bez distribučného kľúča je nepodpísaný a nie je určený na nasadenie.
- 21 jednotkových testov a 8 instrumentačných testov vrátane obnovy, šifrovania, prerušenej transakcie a prehrávania prešlo na TV ARM64 emulátore Android 16.
- Ďalšie dva instrumentačné testy overili všetky prístupové hranice údržby a skutočné APK s platným podpisom, iným podpisom, iným package name, nesprávnou verziou, zmeneným obsahom a nesprávnym digestom. `ApkValidationTest` vyžaduje fixtures; bez nich sa explicitne preskočí. Opakovanie pripraví `sh scripts/test-apk-validation.sh emulator-5554` s JAVA_HOME a ANDROID_SDK_ROOT. Skript obnovuje len testovací balík `.verification`.
- Chrome s HTTPS serverom emulátora overil desktop/mobile, SK/EN, nastavenie aktualizácií, šifrovaný export, potvrdenú obnovu, opätovné prihlásenie a diagnostický export. Neboli potrebné externé webové zdroje.
- PackageInstaller zobrazil systémové potvrdenie. Play Protect následne odmietol testovaciu APK ako neznámeho vývojára. Ochrana nebola vypnutá ani obídená. Odmietnutie bolo zaznamenané ako installer_status_3 a kontrolné súčty účtov, programu a videa zostali rovnaké. Automatická záloha pred inštaláciou vznikla.
- Úspešná samoaktualizácia vrátane MY_PACKAGE_REPLACED, živé vydanie v GitHub Releases a fyzický Philips zostávajú na záverečné overenie. Zatiaľ neexistuje GitHub repozitár ani distribučný podpisový kľúč.

Systémové zálohovanie Androidu zostáva zapnuté podľa voľby používateľa. Šifrovaný export ParkSnow je naďalej samostatnou možnosťou zálohy konfigurácie.
