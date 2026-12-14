# Lab 8 – Rapoarte si teste JUnit/Mockito

Vezi [README_LAB8.md](README_LAB8.md) pentru pornire, rapoarte R1–R4, testare si upgrade. Documentatia anterioara Lab 7 este pastrata mai jos.

# ToySocialNetwork — MAP Laborator 7 (JavaFX + PostgreSQL)

Proiectul **Lab 6** a fost extins, nu recreat. Istoricul Git al laboratoarelor 5 si 6 a fost pastrat; noua interfata grafica foloseste aceleasi repository-uri JDBC paginate si aceeasi arhitectura Repository -> Service -> GUI. Consola veche (`Main.java`, `ConsoleUI.java`) ramane in cod doar pentru referinta; **aplicatia principala porneste cu `StartApplication.java`**.

## Pornire in IntelliJ pe Windows (PAS CU PAS)

0. Dezarhiveaza fisierul ZIP si intra in directorul interior `MAP_ToySocialNetwork_Lab7` (cel cu `build.gradle.kts` si `gradlew.bat`).
1. IntelliJ -> **Open** -> alege directorul `MAP_ToySocialNetwork_Lab7`. Accepta **Trust Project** si **Load Gradle Project**.
2. In **Settings -> Build, Execution, Deployment -> Build Tools -> Gradle**, alege **Gradle JVM: JDK 17** (sau JDK 21 daca preferi). Proiectul compila pentru Java 17.
3. Porneste serviciul **PostgreSQL 17** pe laptop. Deschide pgAdmin 4 si selecteaza baza de date **socialnetwork** folosita la Laboratoarele 5/6.
4. In pgAdmin -> baza `socialnetwork` -> **Query Tool** ruleaza o singura data **`sql/lab7_friend_requests.sql`**. NU crea alta baza: scriptul adauga `friend_requests` peste tabelele `users` si `friendships` existente. Daca lipsesc acestea, ruleaza mai intai `sql/socialnetwork.sql` in aceeasi baza.
5. In `src/main/resources/config.properties` modifica **doar parola locala**: `db.password=PAROLA_TA_REALĂ`, asigura-te ca ai `repository.type=DATABASE`, `db.url=jdbc:postgresql://localhost:5432/socialnetwork` si `paging.pageSize=3`.
6. **Gradle -> Tasks -> build -> build**. La prima rulare Gradle are nevoie de internet sa descarce JavaFX si driverul PostgreSQL.
7. **Gradle -> Tasks -> application -> run**. Acest task seteaza automat modulele si bibliotecile native JavaFX pentru Windows. Se deschide fereastra **ToySocialNetwork | MAP Laborator 7**.

**Important:** nu porni `Main.java`: acela este entrypoint-ul vechi al consolei Lab 6. Poti porni `StartApplication.java` din IDE daca modulele sunt configurate, dar task-ul Gradle `run` este metoda recomandata.

**JavaFX nu necesita instalare separata**: pluginul `org.openjfx.javafxplugin` 0.1.0 descarca JavaFX 21.0.9 (`javafx.controls`, `javafx.fxml`). `module-info.java` declara modulele, iar Gradle configureaza dependintele.

## Demonstratie pentru profesor (in aceasta ordine)

1. In `config.properties` arata `repository.type=DATABASE`, `paging.pageSize=3`, fara sa arati parola.
2. In GUI, navigheaza prin utilizatori cu butoanele **Inapoi**/**Inainte** si urmareste `Pagina x din y`.
3. Apasa **+ Adauga**, introdu prenumele cu litera mare si numele; in tabela apare ID-ul generat de PostgreSQL. **Modifica** utilizatorul intr-o fereastra separata; pentru **Sterge** apare confirmare.
4. Selecteaza utilizatorul **A**. In campul `Trimite cerere catre ID` introdu ID-ul utilizatorului **B** si apasa **Trimite invitatie**. Apare PENDING in tab-ul `Cereri trimise`.
5. Selecteaza utilizatorul **B** in tabela utilizatorilor. In tab-ul **Cereri primite**, selecteaza cererea si apasa **Accepta**. Statusul devine APPROVED, iar in tab-ul **Prieteni** apare A.
6. Selecteaza inapoi utilizatorul A: apare si B in lista sa de prieteni. In pgAdmin ruleaza `select * from friend_requests order by id desc;` si `select * from friendships order by id1, id2;` pentru a demonstra persistenta reala.
7. Incearca o invitatie duplicata (sau spre tine): apare `MessageAlert` specific. Trimite o invitatie catre utilizatorul C si apasa **Refuza** in contul lui C; statusul devine REJECTED, fara prietenie.
8. Arata `SocialNetworkService` si pattern-ul Observer: dupa salvare se cheama `notifyObservers()`; `MainController.update()` reface `ObservableList`-urile si paginarea.
9. In pgAdmin sterge un utilizator de test creat la demonstratie si observa `ON DELETE CASCADE` asupra cererilor/prieteniilor asociate (sau prin GUI, cu confirmare).
10. Gradle -> Tasks -> documentation -> **javadoc**. Deschide `build/docs/javadoc/index.html`.

## Clase si modificari Lab 7

| Fisier | Rol |
|---|---|
| `app/StartApplication.java` | JavaFX `Application`, incarca FXML, injecteaza service prin setter |
| `app/ServiceBootstrap.java` | Construieste repository-uri via `RepositoryFactory`, apoi `SocialNetworkService` |
| `gui/controller/MainController.java` | `TableView`, `ObservableList`, navigare, emitere si raspuns cereri, Observer |
| `gui/controller/EditMessageTaskController.java` | Dialog add/edit (`selectedUser == null` -> add), apeluri in Service |
| `gui/utils/MessageAlert.java` | Alerta eroare, informatie si confirmare; fara stack trace |
| `fxml/main-view.fxml`, `fxml/edit-user.fxml` | Ferestre grafice separate de cod |
| `css/app.css` | Stiluri JavaFX |
| `domain/CererePrietenie.java` | Entitate ID Long, fromId, toId, status, date |
| `domain/FriendRequestStatus.java` | Enum `PENDING`, `APPROVED`, `REJECTED` |
| `repository/FriendRequestRepository.java` | Contract request repository cu paginare si operatii tranzactionale |
| `repository/CererePrietenieDbRepository.java` | JDBC si tranzactie la acceptare |
| `service/SocialNetworkService.java` | Reguli de business: fara sine, prietenie existenta, PENDING duplicat; raspunde doar destinatarul; Observable |
| `utils/observer/Observer.java`, `Observable.java` | Pattern Observer la mutatii |
| `repository/RepositoryFactory.java` | Creeaza CererePrietenieDbRepository |
| `sql/lab7_friend_requests.sql` | Tabela/indexuri pentru invitatii, FK CASCADE |
| `build.gradle.kts`, `module-info.java` | JavaFX modules si entrypoint-ul GUI |
| `tests/Lab7Tests.java`, `Lab7DatabaseTests.java` | Verificari fara DB si integrare PostgreSQL |

## Regulile cererilor, pe scurt

- La trimitere: ambii utilizatori trebuie sa existe si sa fie diferiti; nu pot fi prieteni deja; nu trebuie sa existe `PENDING` in niciun sens. DB are si index partial unic pentru a impiedica dubluri la concurenta.
- Prietenia **nu exista** la PENDING. La acceptare, **numai destinatarul** decide; repository-ul blocheaza cererea (`SELECT ... FOR UPDATE`) si face **INSERT in friendships + UPDATE la APPROVED in aceeasi tranzactie**. Daca INSERT-ul esueaza, tranzactia se anuleaza; nu exista acceptare partiala.
- La refuz: `UPDATE ... WHERE status='PENDING'` -> `REJECTED`, fara prietenie.
- Cererile raspunse raman in istoricul expediate/primite. Statusul poate fi schimbat o singura data.
- Stergerea unui user declanseaza `ON DELETE CASCADE` in tabelele `friendships` si `friend_requests`.

## Teste

- `Gradle -> Tasks -> verification -> lab3Regression`  (59 de verificari)
- `Gradle -> Tasks -> verification -> lab4Regression`  (54)
- `Gradle -> Tasks -> verification -> lab5Regression`  (17)
- `Gradle -> Tasks -> verification -> lab6Regression`  (38)
- `Gradle -> Tasks -> verification -> lab7Regression`  (25)
- `Gradle -> Tasks -> verification -> lab7DatabaseTest` — **necesita PostgreSQL local si scriptul SQL**. Creeaza utilizatori temporari si ii sterge la final.
- `Gradle -> Tasks -> build -> build` include verificari fara PostgreSQL.

**Starea verificarilor la creare:** codul de business si testele Labs 3-7 au trecut compilarea Java 17 si rulari locale fara PostgreSQL (193 verificari). FXML-ul a fost verificat ca XML. **Nu a fost posibila compilarea/rularea reala Gradle+JavaFX/PostgreSQL in mediul de generare, deoarece acesta nu are acces la distributia Gradle/dependintele externe si nici la serverul tau local.** Verificarea finala se face dupa sincronizarea Gradle in IntelliJ pe laptopul tau.

## Unde e JavaDoc?

Genereaza cu `Gradle -> Tasks -> documentation -> javadoc`, apoi deschide `build/docs/javadoc/index.html`. Vechiul `docs/javadoc` din Lab 6 nu este inclus ca documentatie noua: dupa instalarea dependintelor, Gradle genereaza documentatia actualizata.

## Troubleshooting

- **No suitable driver / connection refused:** verifica PostgreSQL pornit, URL-ul si parola din `config.properties`.
- **relation friend_requests does not exist:** ai uitat scriptul `sql/lab7_friend_requests.sql` sau l-ai rulat in alta baza de date.
- **JavaFX runtime components are missing:** porneste **task-ul Gradle `run`**, nu un `java -jar` fara modulele JavaFX.
- **Could not find JavaFX plugin / Gradle network errors:** permite sincronizarea Gradle cu acces la internet, apoi reimporta proiectul.
- **No matching toolchains:** Gradle JVM = JDK 17/21 si ai un JDK instalat; toolchain Java 17 trebuie disponibil.
- **Module javafx.fxml not found:** executa reimport/sync Gradle si asteapta descarcarea dependintelor.
- **Zero users:** adauga doi utilizatori; ID-urile sunt generate de PostgreSQL (nu sunt garantate consecutive dupa stergeri).

