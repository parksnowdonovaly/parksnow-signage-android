# Automatické spúšťanie

Otvorenie ikony ParkSnow automaticky spustí lokálny HTTPS server na uloženom porte a otvorí offline prehrávač. Prázdny program zobrazí hodiny. Pri prvom otvorení si aplikácia na príslušných verziách Androidu vypýta systémové oprávnenia na notifikácie a lokálnu sieť.

Tlačidlo Späť v prehrávači otvorenom cez ikonu vráti používateľa na lokálne nastavenia. Nastavenia sú dostupné aj cez trvalú notifikáciu servera. Návrat do nastavení opakovane nespúšťa prehrávanie.

Po prvom otvorení aplikácie je zapnuté nastavenie „Automaticky spustiť po zapnutí Androidu“. V lokálnych nastaveniach sa dá vypnúť. Po systémovom BOOT_COMPLETED sa obnoví server. Na Androide 10 a novšom sa otvorenie prehrávača z pozadia vyžiada iba pri udelenom oprávnení „Zobrazovať cez iné aplikácie“. Tlačidlo „Povolenie automatického otvorenia“ otvorí systémové nastavenia tohto oprávnenia. Bez neho aplikácia ponúkne otvorenie prehrávača notifikáciou, ak ich systém povoľuje.

Počas bežnej prevádzky sa požiadavka na prevzatie obrazovky neopakuje. Automatické obnovenie služby po jej ukončení systémom obnovuje server s uloženým portom. Výslovné zastavenie servera používateľom službu zastaví.

Android po vynútenom zastavení aplikácie cez systémové nastavenia blokuje jej bežné automatické spúšťanie až do ďalšieho ručného otvorenia. Na profesionálnych displejoch sa uplatňujú aj pravidlá firmvéru výrobcu.

Overené na Android TV emulátore s Androidom 16
- otvorenie ikony → prehrávač a HTTPS API,
- skutočný reštart bez oprávnenia na otvorenie z pozadia → server,
- skutočný reštart s oprávnením → prehrávač v popredí aj server.

Philips s Androidom 11 vyžaduje samostatné záverečné overenie.

[Pravidlá spúšťania aktivít](https://developer.android.com/guide/components/activities/secure-bal)
[Spustenie služby po štarte systému](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start)
