# Lokálny server a REST API

Na obrazovke ParkSnow vyberte **Spustiť lokálny server**. Predvolený port je **8090**. Port možno zmeniť v rozsahu 1024 až 65535 pred spustením služby. ParkSnow si naposledy zvolený port zapamätá. Po spustení zobrazí aktuálne IPv4 adresy a port. Po zmene siete možno novú adresu zistiť v nastaveniach Androidu alebo opätovným spustením služby.

Na Androide 17 povoľte prístup k lokálnej sieti. Ak povolíte notifikácie, notifikácia umožní otvoriť ParkSnow alebo zastaviť server. Službu možno zastaviť aj tlačidlom v ParkSnow. Služba pokračuje pri prechode na plochu alebo do inej aplikácie. Po reštarte Androidu, vynútenom zastavení alebo ukončení procesu systémom ju spustite na obrazovke ParkSnow.

## Webová administrácia

Otvorte adresu zobrazenú v aplikácii, napríklad `http://192.168.4.54:8090/`. Zadajte dočasný token z obrazovky ParkSnow. Prehľad zobrazuje stav spojenia, verziu APK, port a dobu behu služby. Po pripojení obnovuje stav každých 15 sekúnd. Jazyk a vzhľad sa ukladajú v prehliadači. Token zostáva v pamäti otvorenej stránky a po opätovnom načítaní ho treba zadať znova.

HTML, CSS a JavaScript sú súčasťou APK a načítavajú sa z rovnakého servera ako REST API. Verejne prístupná je prihlasovacia stránka s jej statickými súbormi. Stav zariadenia vyžaduje token.

Správu médií, playlistov a harmonogramov opisuje [dokumentácia obsahu](media-program.md).

## Prístup k REST API

Na zariadení zvoľte **Zobraziť token API** a token použite v hlavičke `Authorization: Bearer …`. Token je náhodný, existuje v pamäti počas behu služby a zmení sa pri každom jej spustení. API povolí čítanie iba s týmto tokenom. Odpovede zakazujú ukladanie do vyrovnávacej pamäte. Server počúva na sieťových rozhraniach zariadenia. Používajte ho iba v dôveryhodnej LAN alebo cez existujúcu VPN s prístupom k zariadeniu. HTTP obsah ani token nešifruje. Port nezverejňujte smerom do internetu.

| Metóda a cesta | Úspešná odpoveď |
| --- | --- |
| `GET /api/v1/health` | `{"status":"ok"}` |
| `GET /api/v1/status` | Identifikátor služby, verzia APK, port a počet sekúnd od spustenia služby |

Chýbajúci alebo neplatný token vráti `401`, neznáma cesta s platným tokenom `404` a nepodporovaná metóda na známej ceste `405` s hlavičkou `Allow: GET`.

Na Macu môžete token načítať bez jeho uloženia do histórie. Adresu nahraďte hodnotou z obrazovky.

```sh
read -rs 'parksnow_token?Token ParkSnow: '
curl --header "Authorization: Bearer $parksnow_token" http://192.168.4.54:8090/api/v1/status
unset parksnow_token
```

Pri skúške emulátora presmerujte port pomocou `adb -s emulator-5554 forward tcp:18090 tcp:8090` a použite `http://127.0.0.1:18090`. Po skúške ho odstráňte príkazom `adb -s emulator-5554 forward --remove tcp:18090`.
