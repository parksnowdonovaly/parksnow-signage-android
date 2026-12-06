# Médiá, playlisty a harmonogram

Po prihlásení otvorte **Médiá**. Súbory možno vybrať naraz alebo presunúť do oblasti pre nahrávanie. Pri každom súbore sa zobrazuje postup prenosu. V knižnici možno vyhľadať a filtrovať súbory, zobraziť náhľad s rozmermi a dĺžkou videa, zmeniť názov, nastaviť aktivitu a platnosť, alebo súbor odstrániť. Médium použité v playliste najskôr odoberte z playlistu a program uložte.

V časti **Playlisty** vytvorte playlist, pridajte položky a usporiadajte ich presunutím alebo šípkami. Pre obrázky je k dispozícii trvanie 1 až 300 sekúnd na položku. Záložný playlist sa použije mimo zodpovedajúcich pravidiel. Zmeny playlistov a harmonogramu sa ukladajú tlačidlom **Uložiť playlisty a harmonogram**.

V časti **Harmonogram** vyberte playlist, dni v týždni, začiatok, koniec a podľa potreby prvý a posledný dátum platnosti. Prvé zhodné pravidlo zhora má prednosť. Čas a dátum určuje časové pásmo zariadenia. Začiatok je zahrnutý, koniec je vylúčený. Ak je koniec pred začiatkom, interval pokračuje cez polnoc a deň aj dátum platnosti pravidla sa určia podľa jeho začiatku. Rovnaký čas začiatku a konca sa odmietne. Platnosť jednotlivého média sa hodnotí podľa aktuálneho miestneho dátumu.

Prehrávač spustite na obrazovke ParkSnow. Zmeny načíta aj počas prehrávania a nový výber zaradí po aktuálnej položke. Vytvorené playlisty ovládajú výber médií. Keď žiadny playlist neexistuje, používa sa pôvodný cyklus všetkých dostupných aktívnych médií. Ak existujú playlisty, ale žiadne pravidlo sa nezhoduje a záložný playlist chýba, prehrávač čaká na program. Rovnaké správanie platí, keď zvolený playlist nemá dostupné aktívne médiá.

## REST API

Každá trasa vyžaduje [reláciu](local-api.md) v hlavičke `Authorization: Bearer …`. Úprava harmonogramu vyžaduje rolu Admin. Používa sa lokálna adresa zabudovaného servera.

| Metóda a cesta | Účel |
| --- | --- |
| `GET /api/v1/media` | Zoznam médií s identifikátorom, názvom, formátom, veľkosťou, aktivitou a platnosťou |
| `POST /api/v1/media` | Jeden súbor ako surové telo s `Content-Length` a percentovo kódovaným názvom v `X-Media-Name` |
| `PUT /api/v1/media/{id}` | Nahradí nastavenie média. JSON obsahuje `title`, `enabled`, `from` a `until` |
| `DELETE /api/v1/media/{id}` | Odstráni médium, ktoré nie je použité v playliste |
| `GET /api/v1/media/{id}/preview` | JPEG náhľad. Ak sú dostupné, hlavičky `X-Media-Width`, `X-Media-Height` a `X-Media-Duration-Ms` popisujú zdroj |
| `GET /api/v1/program` | Aktuálna revízia, záložný playlist, playlisty a pravidlá |
| `PUT /api/v1/program` | Atomicky nahradí celý program. Očakáva zhodnú revíziu z predchádzajúceho GET |

Formát programu:

```json
{
  "revision": 0,
  "defaultPlaylistId": "lobby",
  "playlists": [
    {"id": "lobby", "title": "Vstup", "items": [{"mediaId": "ID_z_kniznice", "seconds": 8}]}
  ],
  "schedules": [
    {"playlistId": "lobby", "days": [1, 2, 3, 4, 5], "start": "08:00", "end": "18:00", "from": "", "until": ""}
  ]
}
```

Dni sú očíslované od pondelka (1) po nedeľu (7). Dátumy sú vo formáte `YYYY-MM-DD` alebo prázdny reťazec. Pri súbežnej úprave vráti staršia revízia `409` s kódom `program_changed`. Pri pokuse odstrániť použité médium vráti API `409` s kódom `media_in_use`. Poškodené a neúplné prenosy sa nezverejnia v knižnici. Súbory sa kopírujú po častiach s limitom knižnice 16 GiB a rezervou voľného miesta 2 GiB.
