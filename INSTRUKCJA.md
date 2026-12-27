# FirestarDuels (Paper 1.21.4, Java 21)

UWAGA: plugin czysci ekwipunek graczy w swiecie lobby i przy wejsciu na serwer
(po ustawieniu lobby). Instaluj go tylko na serwerze duels, nie na survival/FFA.

## Budowanie przez GitHub
1. Nowe repozytorium, wrzuc CALA zawartosc folderu (razem z .github).
2. Zakladka Actions -> build -> po zielonym ptaszku pobierz artefakt FirestarDuels.
3. Plik jar do plugins/ i restart serwera.

## Pierwsza konfiguracja (jako OP)
1. Stan w lobby: /da setlobby
2. Zbierz itemy kitu do ekwipunku, ikone trzymaj w rece: /da kit create Miecz
3. Kit z budowaniem: /da kit build UHC
4. /da arena create a1, potem stan w odpowiednich miejscach:
   /da arena pos1 a1   (start gracza 1)
   /da arena pos2 a1   (start gracza 2)
   /da arena rog1 a1   (dolny rog areny)
   /da arena rog2 a1   (gorny, przeciwny rog; z zapasem w gore)
5. Kazda arena obsluguje jedna walke naraz, wiec zrob ich kilka.

Areny nie moga sie nakladac ani obejmowac lobby.

## Komendy graczy
/kolejka /duel /party /leave /spec /stats /top /historia /kiteditor /savekit /resetkit

## Admin
/da help

## Czego nie ma
Walk z botami i trybu igrzysk z nagrania.
