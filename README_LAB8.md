# MAP – Laboratorul 8 (2026–2027)

Extensie peste Lab 7: JavaFX, PostgreSQL, MVC, Observer, rapoarte și teste JUnit/Mockito.

## Pornire

1. Dacă folosești varianta completă, deschide folderul proiectului în IntelliJ (proiect Gradle). Folosește JDK 17 pentru toolchain (sau configurația compatibilă folosită la Lab 7).
2. În `src/main/resources/config.properties` păstrează configurația locală din Lab 7 (URL, user, parola ta). În arhiva completă există doar o configurație generică; în arhiva de upgrade nu există acest fișier.
3. Pornește PostgreSQL și folosește baza `socialnetwork` existentă. **Nu se adaugă tabele și nu se șterg date.** Dacă pornești de la o bază nouă, execută scripturile Lab 5 și Lab 7 în ordinea descrisă în README-ul inițial.
4. Reîncarcă proiectul Gradle din IntelliJ. Rulează `StartApplication` sau task-ul `application > run`.
5. Selectează un utilizator și apasă **Rapoarte**. Fiecare tab are propriul buton Calculeaza.

Pe Windows, din rădăcina proiectului:

```powershell
.\gradlew.bat test
.\gradlew.bat lab8ReportRegression
.\gradlew.bat check
.\gradlew.bat javadoc
.\gradlew.bat run
```

Pe Linux/macOS, înlocuiește `.\gradlew.bat` cu `./gradlew`. Testele JUnit și regresiile implicite nu au nevoie de PostgreSQL. `lab7DatabaseTest` este opțional și necesită baza locală; nu îl rula fără să verifici ce date de test creează/șterge. Documentația HTML: `build/docs/javadoc/index.html`. Raportul JUnit: `build/reports/tests/test/index.html`.

## Rapoarte

| Raport | Metoda din RaportService | Rezultat |
|---|---|---|
| R1 | `history` | `List<HistoryEntry>`: prietenii create și cereri trimise/primite, cronologic; ambele date incluse |
| R2 | `topUsers` | `List<UserStat>`: clasament global, descrescător după numărul de prieteni, apoi nume de familie, prenume și ID |
| R3 | `suggestions` | `List<Suggestion>`: prietenii prietenilor, exclus utilizatorul curent și prietenii direcți, după numărul de prieteni comuni |
| R4 | `statistics` | `Statistics` cu liste de `StatusCount` și `MonthCount`: cereri pe status și prietenii create pe luni, pentru utilizatorul curent |

R1 folosește data creării cererii și statusul ei actual; R4 include toate cele trei statusuri, inclusiv cele cu zero cereri, și lunile în care există prietenii. Rapoartele reflectă doar datele păstrate în tabelele existente (relațiile șterse anterior nu pot fi reconstituite fără istoric separat). R2 și R3 încarcă prieteniile o singură dată per calcul și construiesc graful de adiacență cu `groupingBy` + `mapping` + `toSet`. Nu se transmit map-uri în GUI. Nu există bucle sau `forEach` care acumulează rezultate în `RaportService`.

## Teste

- `CererePrietenieServiceTest`: 10 teste JUnit 5 cu repository-uri `@Mock`, `when`, `verify`, `assertThrows` (cerere către sine, duplicat în ambele direcții, acceptare, refuz și cazuri suplimentare).
- `RaportServiceTest`: 7 teste JUnit 5/Mockito pentru rapoarte, ordonare, limite și cazuri fără activitate.
- `Lab8ReportChecks`: 17 verificări suplimentare, fără dependențe externe, utilizând repository-uri în memorie.
- Regresiile Lab 3–7 sunt păstrate.

Acceptarea păstrează contractul atomic din Lab 7: `verify(requests).approveAndCreateFriendship(...)` verifică apelarea operației care persistă atât prietenia, cât și statusul APPROVED. Nu se execută separat `friendships.save`, pentru a nu pierde atomicitatea tranzacției JDBC. Testul de refuz verifică explicit că operația atomică și `friendships.save` nu sunt apelate. Testele Mockito verifică interacțiunile Service–Repository, nu execuția SQL. Testul anterior `Lab7DatabaseTest` verifică separat persistența reală, pe PostgreSQL.

## Demonstrație rapidă

- Creează utilizatori de test A, B, C, D și unul izolat E (folosește prenume cu majusculă). Acceptă invitații pentru A–B, A–C, B–D și C–D. D trebuie să apară ca sugestie pentru A cu 2 prieteni comuni.
- Pentru A, verifică R1 cu o perioadă care include ziua testului și cu o perioadă fără activitate; încearcă o perioadă inversată și apasă Goleste pentru date lipsă. Apare MessageAlert, nu o excepție în UI.
- R2: alege N suficient de mare încât să apară și utilizatorul E cu 0 prieteni. La egalitate, verifică ordinea alfabetică.
- R4: trimite și respinge o cerere suplimentară; verifică numerele de pe grafic și în legenda textuală. Selectează E și verifică raportul gol.
- Rulează `test` și `javadoc`, apoi deschide rapoartele HTML respective.

## Aplicare peste repository-ul GitHub existent

Recomandat: folosește **arhiva UPGRADE** și extrage fișierele în rădăcina proiectului Lab 7 existent, acolo unde sunt `build.gradle.kts`, `.git` și `src`. Acceptă înlocuirea fișierelor indicate după ce ai salvat modificările locale. Arhiva de upgrade nu conține `.git`, `config.properties`, `sql` sau fișiere de build, deci păstrează istoricul, remote-ul și parola. Arhiva completă are propriul istoric local pornit din arhiva originală Lab 7 (nu conține commit-ul tău ulterior de pe GitHub); nu o împinge forțat peste remote.

După verificare, în proiectul existent:

```powershell
git status --short
git add -- build.gradle.kts settings.gradle.kts README.md README_LAB8.md readme.txt src/main/java src/main/resources/fxml src/test/java
git diff --cached --stat
git commit -m "Lab 8: reports and Mockito tests"
git push
```

Nu folosi `git add .` până nu sunt curățate fișierele accidentale cu nume lungi din proiectul tău. Nu include configurația cu parola PostgreSQL.

## Verificări efectuate în mediul de generare

- Compilare cu `javac --release 17` pentru sursele non-JavaFX, fără `module-info.java` (inclusiv RaportService și CererePrietenieService).
- 193 verificări Lab 3–7 și 17 verificări Lab 8 executate cu succes, fără baze de date.
- Fișierele FXML au fost validate ca XML, iar identificatorii și handler-ele verificate în clasele controller.
- Gradle nu a putut descărca distribuția (DNS indisponibil). Cele 17 teste JUnit/Mockito sunt scrise, dar nu au fost executate aici; compilarea JavaFX modulară, pornirea ferestrelor, verificarea pe PostgreSQL și task-urile Gradle rămân de rulat local.
