# Oznamy

V administrácii otvorte **Oznamy → Nový oznam**. Zadajte slovenský nadpis, podľa potreby text a anglickú verziu, kategóriu, režim a platnosť. Dátumy zadáva prehliadač vo svojom časovom pásme a zariadenie ukladá presné časové okamihy. Nové a duplikované oznamy treba aktivovať samostatne.

**Výhradné** oznamy majú v otvorenom prehrávači prednosť pred médiami a môžu ich pozastaviť. **Medzi obsahom** sa oznam vloží po nastavenom počte dokončených položiek. Ak program neobsahuje médium, dostupné oznamy sa striedajú podľa trvania. Po ukončení výhradných oznamov pokračuje prehrávač ďalšou položkou bežného programu. Nový výhradný oznam vyššej kategórie preruší oznam nižšej kategórie pri najbližšej kontrole, približne do sekundy. Ostatné platné výhradné oznamy dostávajú priestor pri ďalšom striedaní. Oznamy sa ukladajú na zariadení a prehrávajú sa bez internetu.

Správa používa overené relácie Admin a Editor. Lokálny WebView vykreslí obraz oznamu len počas jeho zobrazenia; ExoPlayer počas toho zostáva pozastavený. Editor obsahuje predpripravené šablóny Anthiasu a okamžitý náhľad. Čítanie oznamov beží mimo hlavného vlákna. Pri dočasnej chybe čítania sa používa posledný známy stav, pričom platnosť sa naďalej vyhodnocuje. Po skončení posledného oznamu pri prázdnom programe sa zobrazia hodiny.

Regresné overenie zahŕňa pravidlá rotácie v jednotkových testoch a prehrávanie lokálneho MP4, obrázka a oznamov cez Android instrumentačný test. Test prehrávača obnovuje pôvodnú konfiguráciu a odstraňuje svoje skúšobné médiá. Overenie na emulátore Android TV s Androidom 16 nepotvrdzuje správanie Philipsu s Androidom 11.
