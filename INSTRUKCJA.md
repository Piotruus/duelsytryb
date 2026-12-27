# FirestarDuels (Paper 1.21.4, Java 21)

UWAGA: plugin czysci ekwipunek graczy w swiecie lobby i przy wejsciu na serwer
(po ustawieniu lobby). Instaluj go tylko na serwerze duels, nie na survival/FFA.

## Budowanie przez GitHub
1. Nowe repozytorium, wrzuc CALA zawartosc folderu (razem z .github).
2. Zakladka Actions -> build -> po zielonym ptaszku pobierz artefakt FirestarDuels.
3. Plik jar do plugins/ i restart serwera.

## Start
1. Wgraj jar i uruchom serwer: kity i areny (swiat duels_areny) tworza sie same.
2. Stan w lobby i wpisz /da setlobby.
Jesli /mv list nie pokazuje duels_areny:
/mv import duels_areny normal --generator FirestarDuels   (Multiverse 4: -g FirestarDuels)

## Komendy graczy
/kolejka /duel /party /leave /spec /stats /top /historia /kiteditor /savekit /resetkit

## Admin
/da help

## Czego nie ma
Walk z botami i trybu igrzysk z nagrania.
