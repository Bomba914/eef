# EasyFind (Fabric, Minecraft 1.21.11)

`/easyfind` otwiera GUI z edytorem siatki 2D bedrocka.

## Budowanie
1. Potrzebujesz JDK 21.
2. W folderze projektu wygeneruj wrapper (jednorazowo): `gradle wrapper --gradle-version 9.2.1`
   (albo skopiuj `gradlew`, `gradlew.bat` i folder `gradle/` z szablonu na https://fabricmc.net/develop/template/).
3. `./gradlew build` -> gotowy jar w `build/libs/easyfind-1.0.0.jar`
4. Wrzuć jar + Fabric API do folderu `mods`.
   Test w IDE: `./gradlew runClient`.

## Obsługa
- LPM: stawia bedrock, PPM: usuwa, przeciąganie maluje (linie bez dziur).
- W-/W+/H-/H+: rozmiar siatki (1-64). Wyczyść / Odwróć / Wypełnij / Ramka.
- Zapisz: układ ląduje w `config/easyfind/layouts/<nazwa>.txt`.
- Wczytaj: lista zapisanych układów z boku. Możesz też PRZECIĄGNĄĆ plik `.txt` albo `.png` na okno gry.
  - `.txt`: `#` = bedrock, `.` = pusto
  - `.png`: ciemny, nieprzezroczysty piksel = bedrock (max 64x64)
- Ustawienia (prawy górny róg): zmiana nazwy komendy. Zapisuje się w `config/easyfind.json`
  i zaczyna działać po ponownym wejściu na świat/serwer.
