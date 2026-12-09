# Offline prehrávanie

V ParkSnow vyberte **Importovať médiá** a zvoľte jeden alebo viac súborov v systémovom výbere. Podporované sú MP4 s videom, JPEG, PNG a WebP. Nastavte dĺžku obrázka v sekundách a vyberte **Prehrať offline**. Prehrávač zobrazí všetky importované položky v poradí importu a po poslednej zopakuje prvú. Na ukončenie použite tlačidlo Späť. Po dočasnom odchode z prehrávača aplikácia uvoľní dekodér a po návrate pokračuje z uloženej pozície.

Niektoré Android TV majú iba zástupnú aplikáciu pre systémový výber súborov. Alternatívou je **Importovať z priečinka Inbox**. Pri autorizovanom ADB možno naplniť priečinok aplikácie bez rootu. Nasledujúci príklad cieli výlučne na TV emulátor.

```sh
adb -s emulator-5554 shell mkdir -p /sdcard/Android/data/sk.parksnow.signage/files/inbox
adb -s emulator-5554 push 01-video.mp4 /sdcard/Android/data/sk.parksnow.signage/files/inbox/
adb -s emulator-5554 push 02-obrazok.png /sdcard/Android/data/sk.parksnow.signage/files/inbox/
```

Inbox sa spracuje podľa názvu súboru. Vyčistite ho ručne až po úspešnom importe, ak rovnaké súbory pri ďalšom importe nechcete pridať druhýkrát. Prehrávanie používa interné kópie, ktoré po importe fungujú aj bez pôvodného súboru, USB média, servera alebo internetu.

## Úložisko a prehrávač

- Import kopíruje súbor po častiach do dočasného súboru. Po kontrole formátu ho atomicky premenuje v rovnakom adresári. Pred importom a počas kopírovania sleduje limit knižnice 16 GiB a rezervu voľného miesta 2 GiB. Obrázky majú limit 12 megapixelov a 32 MiB.
- Interné kópie sú mimo systémovej zálohy aplikácie. Nedokončené importy sa nepridajú do prehrávania a pri nasledujúcom importe sa odstránia.
- Media3 číta výhradne lokálne súbory. Používa jeden playlist ExoPlayera, prednačítavanie nasledujúcej položky a celoobrazovkový výstup cez `SurfaceView`. Plynulosť prechodov a dekódovanie H.264/H.265 závisia aj od dekodéra zariadenia. [Výstupné plochy Media3](https://developer.android.com/media/media3/ui/surface)
- V základnom cykle sa trvanie obrázka nastavuje spoločne. Webová správa podporuje [playlisty, trvanie na položku a časové pravidlá](media-program.md).

## Overenie etapy

Na ARM64 Android TV emulátore (SDK 36, výstup 1080p) prešla slučka cez 4K zdroj H.264, PNG, zdroj H.265, JPEG a WebP až po opätovné vykreslenie prvého videa. Test prebiehal v režime lietadlo s vypnutou Wi-Fi a po odstránení zdrojových kópií z Inboxu. Overil sa aj návrat z plochy a obnovenie po uspatí obrazovky. Test na Philipse bude súčasťou záverečného overenia na hardvéri.

## Hodiny ParkSnow

Na zariadení zvoľte **Zobraziť hodiny**. Hodiny sa zobrazia aj v otvorenom prehrávači bez aktívneho obsahu. Čas a dátum používajú pásmo Europe/Bratislava. Obrazovka vychádza z pôvodnej šablóny ParkSnow pre Anthias a funguje bez siete. V administrácii môžete cez **Pridať obsah → Hodiny** zaradiť hodiny ako samostatnú položku spoločného plánu. Prehrávač používa rovnakú Media3 časovú os pre videá, obrázky a hodiny; hodiny vykresľuje lokálny WebView nad malým obrázkom zabaleným v APK. Pauza, pokračovanie, preskočenie a slučka platia aj pre hodiny. Predpoveď počasia sa nenačítava.

Súkromný build používa fotografiu © Marek Hajkovsky v `app/src/main/assets/clock/donovaly.jpg` a dodané písmo `app/src/main/assets/admin/Neulis-Bold.woff2`. Oba súbory ostávajú mimo Gitu. Zostavenie z verejných zdrojov používa tmavé pozadie a náhradné písmo, pokiaľ tieto súbory chýbajú.
