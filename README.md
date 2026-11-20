# MAP – ToySocialNetwork – Laboratorul 5 (2026–2027)

Proiect Java 17 / Gradle, continuare Lab 4: rețea de socializare cu utilizatori, prietenii, comunități și trei moduri de persistență: `MEMORY`, `FILE`, `DATABASE` (PostgreSQL prin JDBC).

**Starea verificărilor:** codul a fost compilat cu `javac --release 17`. Au trecut 59 de verificări Lab 3, 54 Lab 4 și 17 Lab 5 fără bază de date. Documentația JavaDoc a fost generată. **Nu a fost disponibil un server PostgreSQL în mediul în care a fost pregătit ZIP-ul**, deci verificările JDBC reale se execută pe laptopul tău, cu instrucțiunile de mai jos.

## 1. Pregătirea PostgreSQL

1. Deschide pgAdmin 4 și creează baza de date `socialnetwork` (dacă nu există deja).
2. În Query Tool pentru `socialnetwork`, execută fișierul [`sql/socialnetwork.sql`](sql/socialnetwork.sql).
3. Scriptul creează `users` și `friendships` doar dacă lipsesc; nu șterge date existente.
4. Verifică `select * from users;` și `select * from friendships;`.

Schema: `users.id` este `bigint generated always as identity primary key`; `friendships` are cheia compusă `(id1,id2)`, `check (id1 < id2)` și două FK spre `users(id)` cu `on delete cascade`.

## 2. Configurare în IntelliJ

1. Dezarhivează proiectul, apoi **File → Open** pe directorul cu `build.gradle.kts`.
2. Gradle JVM: **Java 17**. Lasă IntelliJ să importe wrapper-ul Gradle.
3. Deschide `src/main/resources/config.properties`. Completează `db.password` cu parola locală. În ZIP există un placeholder `PAROLA_TA_AICI`, **nu parola reală**.
4. În `config.properties` selectează `repository.type=DATABASE` pentru laboratorul 5; `MEMORY` și `FILE` rămân disponibile pentru demonstrarea compatibilității.
5. Deschide panoul Gradle → Tasks → build → **build**. Pentru lansarea aplicației, Gradle → Tasks → application → **run**, sau Rulează `ro.ubb.map.app.Main`.
6. În Gradle → Tasks → verification: `lab3Regression`, `lab4Regression`, `lab5Regression`, `lab5DatabaseTest`. Primele trei rulează și la `build`; ultimul este separat, ca să nu eșueze când PostgreSQL nu este pornit.

**Nu comite parola în Git.** `config.properties` este ignorat prin `.gitignore`. În Git se păstrează doar `config.example.properties` cu placeholder.

## 3. Comenzile din consolă

În `DATABASE`, ID-ul este generat de PostgreSQL și nu se transmite manual:

```text
help
users
add-user Ana Pop
add-user Andrei O'Neil
users
add-friend ID_ANA ID_ANDREI
friendships
communities
most-social
remove-user ID_ANA
friendships
exit
```

Înlocuiește `ID_ANA` și `ID_ANDREI` cu **valorile afișate de aplicație**. Nu presupune că sunt `1` și `2`, deoarece secvența SQL poate avea deja valori consumate.

În modurile `FILE` și `MEMORY`, rămâne sintaxa veche:

```text
add-user 10 Ana Pop
```

## 4. Ce s-a modificat față de Laboratorul 4

| Fișier | Modificare |
|---|---|
| `domain/Entity.java` | ID temporar `null`, atribuire o singură dată prin `setId()`. `equals/hashCode` funcționează și înainte de salvare. |
| `domain/User.java` | Constructor suplimentar `User(String firstName, String lastName)` pentru inserarea DB. Constructorul cu ID este păstrat. |
| `validation/StrictUserValidator.java` și `LenientUserValidator.java` | ID `null` acceptat înainte de inserarea DB; dacă există ID, trebuie să fie pozitiv. Regula de nume Lab 4 rămâne. |
| `repository/Repository.java` | Metoda `default generatesIds()` este `false` pentru compatibilitate. |
| `repository/InMemoryRepository.java` | Refuză `save()` sau `update()` cu ID `null` pentru a nu strica modurile MEMORY/FILE. |
| `repository/UtilizatorDbRepository.java` | CRUD JDBC; `insert` fără ID, `getGeneratedKeys()` și `entity.setId(generatedId)`; SQL parametrizat. |
| `repository/PrietenieDbRepository.java` | CRUD JDBC cu două ID-uri, dată `Timestamp`, `on conflict ... do nothing` pentru duplicate. |
| `service/SocialNetworkService.java` | Supraîncărcare `addUser(String,String)` care returnează userul cu ID generat; vechiul `addUser(long,String,String)` rămâne pentru MEMORY/FILE. În DATABASE, `removeUser` lasă baza să efectueze `ON DELETE CASCADE`. |
| `ui/ConsoleUI.java` | `add-user PRENUME NUME` în DATABASE și mesaj cu ID-ul returnat; ajutor contextual. |
| `repository/RepositoryFactory.java`, `app/Main.java` | Păstrate: Factory folosește configurația și constructorii DB deja existenți. |
| `build.gradle.kts` | Driver PostgreSQL, Java 17, sarcini de regresie main-based Gradle. |
| `sql/socialnetwork.sql` | Scriptul tabelelor și constrângerilor cerute. |

### De ce `Entity.setId()`?

`new User("Ana", "Pop")` are inițial `getId() == null`. `UtilizatorDbRepository.save()` execută `insert into users (first_name,last_name) values (?,?)`, citește cheia cu `getGeneratedKeys()` și apelează `entity.setId(generatedId)`. Metoda de Service returnează acum acel obiect, iar ConsoleUI afișează ID-ul real. `setId()` nu permite schimbarea unui ID deja atribuit. Entitățile cu ID `null` nu se folosesc drept chei într-un Map/Set înainte de salvare.

### De ce `ON DELETE CASCADE`?

Am ales varianta permisă de cerință la nivel de SQL: o comandă `delete from users where id=?` elimină simultan prieteniile dependente. Pentru `MEMORY` și `FILE` am păstrat ștergerea prieteniilor din Service cu logica veche de compensare la erori. Astfel, în baza de date nu facem multe ștergeri separate fără o tranzacție comună.

### Contractul repository-ului

Am păstrat contractul Lab 3–4: `findOne(id)` returnează entitatea sau `null`; `save()` returnează `null` la inserare reușită sau entitatea deja existentă la duplicat; `update()` returnează `null` la succes sau argumentul dacă ID-ul lipsește; `delete()` returnează entitatea ștersă sau `null` dacă nu exista. `Optional.ofNullable()` în Service rămâne pentru căutări. **Nu am schimbat interfața în `Optional<E>`**, astfel încât implementările MEMORY/FILE să rămână compatibile.

### JDBC și gestionarea excepțiilor

- `Connection`, `PreparedStatement` și `ResultSet` sunt deschise în **try-with-resources**.
- Datele de la utilizator sunt trimise ca parametri `?` (`setString`, `setLong`, `setTimestamp`), nu concatenate în SQL.
- `SQLException` este împachetată în `RepositoryException`, cu cauza păstrată.
- În `ConsoleUI` se afișează doar mesajul de eroare, **fără stack trace**.
- Lipsa serverului/tabelului produce `RepositoryException`. `Main` interceptează erorile de pornire și afișează mesajul.

## 5. Verificări pentru profesor

1. `select * from users order by id;` și `select * from friendships order by id1,id2;` în pgAdmin.
2. `add-user Ana Pop` → ID generat și afișat. Repetă de câteva ori; folosește ID-urile returnate.
3. `add-user Andrei O'Neil` → apostroful rămâne text simplu, nu devine instrucțiune SQL.
4. Creează o prietenie cu ID-urile reale și verific-o în pgAdmin.
5. Oprește aplicația, pornește-o din nou cu DATABASE → datele persistă.
6. Schimbă doar `repository.type` în FILE sau MEMORY și rulează din nou: interfața se adaptează fără modificări Java.
7. Șterge un utilizator cu prietenii; verifică în pgAdmin că prieteniile au dispărut prin `ON DELETE CASCADE`.
8. Închide temporar serverul PostgreSQL **doar după ce ai terminat testele**; rulează în DATABASE și verifică un mesaj clar de eroare, fără stack trace. Repornește serverul.
9. Pentru lipsa tabelei, poți prezenta codul de tratare a `SQLException`. **Nu executa `DROP TABLE users` pe datele pe care vrei să le păstrezi.**
10. Verifică `update` și `delete` pe ID inexistent cu clasa `Lab5DatabaseTests` (task-ul explicit `lab5DatabaseTest`).

## 6. Teste și JavaDoc

Testele moștenite `Lab3Tests`, `Lab4Tests` au metode `main()`, nu JUnit. Au fost adaptate doar așteptările vechi că DATABASE este schelet; acum se verifică eroarea JDBC pentru un URL fals de test. `Lab5Tests` folosește un stub de ID generat și nu are nevoie de PostgreSQL. **`gradle build` le execută prin task-urile JavaExec de regresie**; task-ul convențional `test` rămâne dezactivat pentru a evita eroarea de descoperire JUnit din versiunea Lab 4.

Testul real `Lab5DatabaseTests` este separat și creează/șterge două înregistrări temporare în baza configurată. Îl rulezi explicit doar când PostgreSQL este pornit. Nu șterge datele de exemplu existente.

JavaDoc a fost actualizat și generat la `docs/javadoc/index.html`. Se poate regenera prin Gradle → Tasks → documentation → `javadoc` sau cu `javadoc` din JDK 17.

## 7. Git și predare

Arhiva conține un repository Git local cu o versiune de referință a proiectului Lab 5 (istoric nou, fără commiturile vechi care ar putea conține configurări sensibile); `.gitignore` exclude `config.properties`. Pentru o predare prin ZIP se pot trimite sursele Gradle, `sql`, `data`, documentația și `config.example.properties`. Îl deschizi în IntelliJ și introduci parola locală în `config.properties`.

Detaliile pentru întrebările de la profesor sunt în [`GHID_PREZENTARE_LAB5.md`](GHID_PREZENTARE_LAB5.md).
