# Skúška prepínania

Debug skúška vyvolá z procesu ParkSnow jeden pokus o otvorenie jeho vlastnej aktivity po uplynutí časovača. Android môže požiadavku odmietnuť bez výnimky. Úspech potvrdzuje viditeľná obrazovka ParkSnow a záznam `window focus=true` po žiadosti. Časovač závisí od toho, že Android ponechá proces aktívny.

## Philips 55BDL4650D

1. Skúšku vykonajte v dohodnutom testovacom okne. Skontrolujte, že QEX beží a že cez **SOURCE → Custom** vidíte jeho obsah.
2. Nainštalujte debug APK a ručne spustite ParkSnow zo zoznamu aplikácií.
3. Stlačte **Skúsiť spustenie o 30 sekúnd** a pred uplynutím časovača prejdite cez **SOURCE → Custom** na QEX. Sledujte obrazovku aspoň 45 sekúnd od stlačenia tlačidla. Zaznamenajte, čo sa zobrazí a po koľkých sekundách.
4. Ak sa ParkSnow zobrazí, vráťte sa cez **SOURCE → Custom** a overte, že QEX znova prehráva obsah. Návrat tlačidlom **Opustiť ParkSnow** iba presúva úlohu ParkSnow na pozadie.
5. Ak Philips v systémových nastaveniach ponúka pre ParkSnow prístup **Zobrazovať cez iné aplikácie**, skúšku zopakujte po jeho výslovnom povolení. Po skúške ho odoberte.
6. Pri probléme ukončite skúšku voľbou **SOURCE → Custom**. Ak je dostupné autorizované ADB, uložte výpis nižšie aj s verziou firmvéru Philipsu. Pri úspechu zopakujte skúšku trikrát v testovacom okne a zaznamenajte každý výsledok.

```sh
adb logcat -d -s ParkSnowSwitch ActivityTaskManager
```

## Android TV emulátor s ADB

Spustite ParkSnow z launchera a prejdite na Home. Pošlite explicitný broadcast do debug prijímača, ktorý vyžaduje oprávnenie `android.permission.DUMP` dostupné autorizovanému ADB shellu.

```sh
adb shell am broadcast -a sk.parksnow.signage.debug.PROBE -n sk.parksnow.signage/.SwitchProbeReceiver
```

Po piatich sekundách skontrolujte stav a fokus.

```sh
adb logcat -d -s ParkSnowSwitch
adb shell dumpsys activity activities
```

Pre druhý variant povoľte na emulátore `SYSTEM_ALERT_WINDOW`, zopakujte skúšku z Home a prístup vráťte do predvoleného stavu.

```sh
adb shell appops set sk.parksnow.signage SYSTEM_ALERT_WINDOW allow
adb shell appops set sk.parksnow.signage SYSTEM_ALERT_WINDOW default
```

ADB variant kontroluje doručenie signálu a správanie Androidu. Časovač z obrazovky ParkSnow umožňuje zopakovať skúšku bez ADB signálu. Výsledok z emulátora nepreukazuje prepnutie zdroja Philipsu ani stav QEX. [Obmedzenia spúšťania Android aktivít z pozadia](https://developer.android.com/guide/components/activities/secure-bal)

## Zistenia pre integráciu

Na ARM64 Android TV emulátore (SDK 36) po explicitnom ADB signáli bez povolenia na prekrytie zostal v popredí TV launcher. S povolením získal ParkSnow fokus. V oboch prípadoch sa volanie `startActivity` vrátilo bez výnimky.

Príručka pre 55BDL4650D uvádza predvolený sieťový port SICP 5000 a potvrdzuje, že pri výbere zdroja Custom sa spúšťa aplikácia priradená k tomuto zdroju. Samotné tieto údaje nepotvrdzujú podporu príkazu na otvorenie inej aplikácie. Implementácia SICP vyžaduje overenú špecifikáciu príkazov a skúšku na cieľovom firmvéri. [Príručka Philips pre 55BDL4650D](https://www.documents.philips.com/assets/20241017/383fdc8875804d72a2e2b20c006c8e1a.pdf#page=53)
