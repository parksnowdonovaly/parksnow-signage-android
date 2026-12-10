# Stav prehrávania a obnova zaseknutej časovej osi

Diagnostika → **Stav a výkon prehrávania** zobrazuje údaje skutočne bežiaceho Media3 prehrávača: režim Activity/prekrytie, aktuálny formát videa, mená aktívnych dekodérov, vykreslené/zahodené/preskočené snímky, najviac zahodených snímok za sebou, percento zahodených, približný čas čakania na dáta, prechody a počty zaseknutí/obnovy. Dekodéry môžu zahŕňať prednačítanie. Počítadlá sú za aktuálnu inštanciu prehrávača; po jeho uvoľnení zostáva posledné meranie označené ako neaktívne.

Meranie sa vzorkuje raz za sekundu na hlavnom vlákne; HTTP číta nemennú serializovanú kópiu. Nevytvára diskový zápis pre každú snímku. Web načítava len malý chránený endpoint každé 2 sekundy, pri opustení diagnostiky prestane a v skrytej karte neposiela ďalšie požiadavky. Zoznam hardvérových možností sa automaticky každé 2 sekundy neprepočítava.

- `GET /api/v1/maintenance/diagnostics/playback`: posledná vzorka; len Admin, existujúca autentifikácia a kontrola Origin.
- `GET /api/v1/maintenance/diagnostics/details`: pole `playback` a pri dekodéroch `maxSupportedInstances`.
- Diagnostický export obsahuje `playbackHealth` aj dostupné logy.
- Chýbajúce meranie vracia `available: false`. Nikdy sa nenahrádza vymyslenými číslami.
- `maxSupportedInstances` je deklarácia výrobcu, nie garancia viacerých súbežných 4K videí.
- Počty snímok sú diagnostické počítadlá renderera, nie dôkaz fyzického zobrazenia reklám. Stav QEX zostáva neznámy.

## Kontrola zaseknutia

`StallWatchdog` používa monotónny čas. Ak video má pokračovať, je aktívne a 30 sekúnd sa nemení jeho pozícia:

1. V bežnej Activity sa raz zastaví a znovu pripraví existujúci prehrávač na zachovanej pozícii. Neotvára sa Activity, nemení sa zdroj ani iná aplikácia.
2. Ak obnova nepomôže, aktuálne médium sa preskočí a dostane existujúci 60-sekundový odklad ďalšieho pokusu.
3. V prekrytí sa pri zaseknutí okno odstráni, aby pred spodnou aplikáciou nezostala zamrznutá reklama. Prekrytie sa samo neobnovuje.

Týchto 30 sekúnd je prah **nepohyblivej časovej osi**, nie dĺžka prehrávania. Zdravá slučka nemá časové obmedzenie. Ručná pauza, spánok, strata aktivity/zamerania, oznámenie a systémové potlačenie prehrávania kontrolu nevykonávajú. Obrázky a hodiny sa týmto video watchdogom nekontrolujú. Nejde o detektor všetkých prípadov vizuálne zamrznutého panela, najmä ak Media3 naďalej posúva časovú os.

Udalosti `playback_stalled`, `playback_recovery` a `playback_recovery_failed` sú v rotovanom logu. Pri prekrytí sa zaznamená aj jeho vypnutie. Logy nemenia výkazy Artemisu.

## Overenie

Jednotkové testy pokrývajú nepretržitú slučku, hranicu timeoutu, pauzu/uspatie/potlačenie, zmenu média, seek a návrat monotónneho času. Instrumentácia používa skutočné video, počítadlá snímok, pauzu dlhšiu než prah a úmyselné zastavenie dekodéra bez prípravy. Dvojaplikačný test overuje, že zaseknuté prekrytie zmizne a spodná testovacia aplikácia ostane prehrávať.

Na záverečnom Philipse treba zmerať súbeh skutočného Artemisu a ParkSnow, konkrétne kodeky/rozlíšenia/bitrate, dlhodobé zahrievanie a dostupnosť dekodérov. Emulátor nepotvrdzuje výkon 4K hardvéru.

Referencie: [Media3 AnalyticsListener](https://developer.android.com/reference/androidx/media3/exoplayer/analytics/AnalyticsListener), [DecoderCounters](https://developer.android.com/reference/androidx/media3/exoplayer/DecoderCounters), [limity súbežných dekodérov](https://developer.android.com/reference/android/media/MediaCodecInfo.CodecCapabilities#getMaxSupportedInstances()).
