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
