# ParkSnow Signage

Lokálny digital signage systém pre Android vo vývoji. Aplikácia obsahuje Android TV obrazovku, debug skúšku návratu ParkSnow do popredia, automaticky spúšťaný lokálny HTTPS server a offline prehrávač. Na cieľovom Philipse sa návrat na QEX robí ovládačom cez **SOURCE → Custom**.

## Zostavenie

Otvorte projekt v Android Studio. Aktuálny Gradle wrapper používa JDK 25 a projekt potrebuje Android SDK 37.0 na zostavenie. Na macOS možno použiť JBR dodaný s Android Studio.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug :app:testVerificationUnitTest :app:lintDebug
```

Instrumentačné testy spúšťajte cez `./gradlew :app:connectedVerificationAndroidTest`. Používajú samostatný balík `sk.parksnow.signage.verification` a vlastné dáta. Bežná debug aplikácia má balík `sk.parksnow.signage`. Pri aktualizácii používanej aplikácie použite `adb install -r` alebo Run v Android Studio.

Debug APK sa vytvorí v `app/build/outputs/apk/debug/app-debug.apk`. Minimálne SDK aplikácie je 26. Cieľová obrazovka s Androidom 11 používa SDK 30.

## Vývoj

1. **Android TV a prepínanie** — spustenie z TV launchera a ručné odovzdanie obrazovky. [Philips integrácia](docs/philips-sicp.md)
2. **Lokálny server** — služba a autentifikované čítanie stavu. [Použitie a dokumentácia REST API](docs/local-api.md)
3. **Prehrávač a úložisko** — Media3, webové nahrávanie do lokálneho úložiska a celoobrazovková slučka. [Použitie prehrávača](docs/offline-playback.md)
4. **Webová administrácia** — responzívny prehľad lokálneho stavu s prihlásením, slovenčinou, angličtinou a voľbou vzhľadu. [Použitie](docs/local-api.md)
5. **Priamy plán médií a harmonogramy** — webový import, knižnica, zmena poradia a plánovanie obsahu. [Použitie a API](docs/media-program.md)
6. **Prístupy** — lokálne HTTPS, jednorazové nastavenie, účty Admin a Editor, relácie a obmedzenie pokusov. [Nastavenie a API](docs/local-api.md)
7. **Philips SICP** — čítanie stavu a jednorazový návrat na existujúci Custom. [Ovládanie obrazovky a skúšky](docs/philips-sicp.md)
8. **Striedanie** — nastavenie podielu, cyklu a týždenného okna s výpočtom plánovaných slotov; vykonávanie blokované do overenia oboch smerov a zisťovania skutočného stavu. [Nastavenia](docs/device-and-playback.md)
9. **Aktualizácie** — GitHub Releases Stable/Beta, overenie integrity a podpisu APK, konfigurácia zdroja a systémové potvrdenie. [Aktualizácie a obnova](docs/maintenance.md)
10. **Diagnostika** — stav pamäte, úložiska a prehrávača, export a rotácia logov; [živé meranie dekodérov/snímok a obnova zaseknutého videa](docs/playback-health.md). [Diagnostika](docs/maintenance.md). Dlhodobá skúška na Philipse ešte zostáva.

Architektúra počíta s oddelením Android prehrávača, úložiska a plánovania od HTTP adaptéra a webového rozhrania. Ovládanie obrazovky a aktualizácie majú samostatné adaptéry. Lokálnu službu a rozhranie HTTP obsahuje balík `server`. Prehrávanie a lokálne úložisko sú oddelené v balíkoch `player` a `media`. Webová administrácia je zabalená v `app/src/main/assets/admin`. Konfigurácia sa ukladá lokálne cez AtomicFile a SharedPreferences. Obnova používa transakčný žurnál; zariadenie nepotrebuje databázový server. [Stav pôvodného zadania](docs/feature-status.md).

[Nastavenia zariadenia, ovládanie a hodiny](docs/device-and-playback.md)

[MIT licencia](LICENSE)

## Distribučné APK

[Trvalý podpis, zostavenie vydania a prvá inštalácia na Philips](docs/release.md).

## Aktualizácie cez GitHub

Oficiálny zdroj Android APK: [parksnowdonovaly/parksnow-signage-android](https://github.com/parksnowdonovaly/parksnow-signage-android/releases).

Vo webovej administrácii otvorte **Nastavenia → Aktualizácie**, zadajte repozitár `parksnowdonovaly/parksnow-signage-android` a kanál **Stable**. Uložte, skontrolujte aktualizácie a stiahnite dostupnú verziu. Inštalácia vyžaduje potvrdenie na TV. Aplikáciu neodinštalujte; aktualizácia s rovnakým podpisom zachová dáta.

Vydanie 1.0.5 (`parksnow-7.apk`) zachováva prihlásenie po obnovení stránky a obsahuje správu používateľov Admin a Editor. Obsahuje aj obnovu zabudnutého webového hesla cez PIN-om chránené nastavenia TV. [Poznámky k vydaniu](docs/releases/1.0.5.md). GitHub účet ani token nie sú na TV potrebné.
