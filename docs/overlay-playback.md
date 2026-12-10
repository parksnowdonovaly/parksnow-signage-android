# Nepretržité prekrytie reklám

Režim je voliteľný, experimentálny a predvolene vypnutý. Zdieľa `PlaybackEngine` s bežným prehrávačom: Media3, slučka, spoločné poradie videí/obrázkov/hodín, oznamy, plánovanie a aktualizácia programu na hranici položky. Nemá 30-sekundový ani iný časový limit. Prehrávanie pokračuje do ručného vypnutia, odobratia oprávnenia, otvorenia našej lokálnej aplikácie, ukončenia služby alebo závažnej chyby prehrávania.

## Použitie

1. V TV nastaveniach ParkSnow → Obrazovka otvorte **Povoliť zobrazovanie nad aplikáciami** a udeľte systémové oprávnenie.
2. Otvorte aplikáciu, ktorá má zostať pod prekrytím. Lokálny server ParkSnow musí bežať.
3. V administrácii → Televízory → **Prekrytie vlastnými reklamami** stlačte **Spustiť prekrytie**.
4. Zastavenie: **Vypnúť prekrytie** vo webe, akcia notifikácie služby alebo otvorenie ParkSnow na TV. Odstránenie okna neodosiela SICP a nemení zdroj.

Používateľ musí mať rolu Admin. Editor nemôže prekrytie spustiť ani vypnúť. Príkazy prehrávača (pauza, pokračovať, predchádzajúca/nasledujúca) ovládajú aktívny spoločný prehrávač.

## Správanie a hranice

- `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE`, plné krytie (`alpha = 1`), hardvérovo akcelerované okno a TextureView; nezakladá novú Activity a nepreberá zameranie. Diaľkové ovládanie smeruje aplikácii pod oknom. Kliknutia/dotyky prijíma prekrytie, neprechádzajú do skrytej aplikácie. `FLAG_NOT_TOUCHABLE` sa nepoužíva: Android v emulátore pri tomto príznaku automaticky znižoval krytie na 80 %.
- Naše prehrávanie v prekrytí je **bez zvuku**, bez žiadosti o audio focus. Zvuk spodnej aplikácie môže zostať počuteľný. Nenastavujeme globálnu hlasitosť ani QEX.
- Vlastníkom okna je už bežiaca foreground služba administrácie. Na API 30+ má vlastný window context; podporovaný fallback na API 26–29.
- Uspatie/uzamknutie dočasne skryje okno a pozastaví prehrávanie; po prebudení/odomknutí pokračuje. Reštart služby, procesu či zariadenia prekrytie automaticky neobnovuje. Existujúce nastavenie bežného automatického štartu sa nemení.
- Otvorenie našej Activity prekrytie zruší. Ak je naša Activity v popredí, API spustenie odmietne; najprv treba otvoriť spodnú aplikáciu.
- Fatálna chyba všetkých dostupných médií odstráni prekrytie, aby nezostala chybová plocha pred spodnou aplikáciou. Jedna poškodená položka sa preskočí.
- `windowAttached`, `screenAwake` a `renderingActive` sú technický stav našej aplikácie. Nie sú dôkazom zobrazenia na fyzickom paneli. `visibility=unverified`, `underlyingPlayback=unknown`; nevytvárame výkazy QEX ani tvrdenie, že zakryté reklamy boli zobrazené. Automatické rozdelenie reklamného času zostáva blokované.

## REST API

Všetky cesty vyžadujú Bearer Admin a existujúcu kontrolu Origin. Žiadne nové verejné endpointy.

- `GET /api/v1/display/overlay`: oprávnenie, active/windowAttached/screenAwake, uptimeSeconds, `timeLimitSeconds: null`, muted a neoverená viditeľnosť.
- `POST /api/v1/display/overlay/start`: idempotentné spustenie bez zmeny zdroja; HTTP 409 pri chýbajúcom oprávnení, spánku/zámku, vlastnej Activity v popredí alebo chybe okna.
- `POST /api/v1/display/overlay/stop`: idempotentné odstránenie okna, bez spúšťania inej aplikácie.
- `GET /api/v1/display`: rovnaký stav v poli `overlay`.

## Reprodukovateľné overenie

`test-fixtures/overlay-underlay` je samostatná testovacia aplikácia, ktorá slučkuje video a pri `onPause` ho zastavuje. Nie je súčasťou produkčného APK a nenapodobňuje interný protokol ani reporting QEX.

```sh
./gradlew -p test-fixtures/overlay-underlay assembleDebug
adb -s emulator-5554 install -r 'test-fixtures/overlay-underlay/build/outputs/apk/debug/Overlay underlay fixture-debug.apk'
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedVerificationAndroidTest
```

Vyžaduje `JAVA_HOME` a Android SDK cez `ANDROID_HOME` pre samostatný fixture projekt. Test používa iba balík `.verification`; hlavné účty a médiá nemení. Ak fixture nie je nainštalovaný, dvojaplikačný test sa explicitne preskočí.

Test prekračuje 30 s (42 s meranej slučky), overuje skutočné video frames, poradie video → hodiny → obrázok, spodnú aplikáciu stále resumed/playing, API Admin/Editor/Origin/metódy/oprávnenie, pauzu/ďalšiu položku, zastavenie, uspatie/prebudenie, zastavenie a obnovu služby bez automatického prekrytia a lokálny únik otvorením ParkSnow.

## Záverečný Philips test

Až na záver: potvrdiť prekrytie nad reálnym Artemisom, pokračovanie jeho obrazu po odstránení bez 30 s odpočtu, chovanie zvuku, dekódovanie oboch videí (osobitne 4K), pamäť/teplotu, uspatie, lokálne vypnutie a význam výkazov na strane QEX. Emulátor nepotvrdzuje správanie Artemisu, firmvéru ani fyzického zdroja.

Referencie Android: [overlay window](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY), [non-focusable flag](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_NOT_FOCUSABLE), [overlay permission](https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW).

## Oprava priehľadnosti – 10. december 2026

Systémový log emulátora potvrdil automatické zníženie alpha z 1,00 na 0,80 pri `FLAG_NOT_TOUCHABLE`. Odstránenie tohto príznaku ponecháva okno bez zamerania, ale plne nepriehľadné; dotyky/kliknutia neprenáša skrytej aplikácii. Vypnutie je dostupné cez web alebo lokálne nastavenia ako predtým.

Rozšírený dvojaplikačný test overil výsledné pixely kompozície na bielom obrázku, blokovanie dotykov (kontrolný dotyk pred prekrytím spodná aplikácia prijala), pokračovanie spodného videa, zmiešanú slučku, stop, spánok/prebudenie a odstránenie zaseknutého prekrytia. Test prešiel bez preskočenia na Android TV API 36. Debug/release build a lint prešli. Fyzický Philips ani Artemis neboli testované.
