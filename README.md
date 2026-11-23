# MAP – ToySocialNetwork – Laboratorul 6 (2026–2027)

Continuare peste **Laboratorul 5**. Aplicația păstrează CRUD-ul JDBC, comunitățile, ștergerea în cascadă și funcționalitățile MEMORY/FILE. În modul `DATABASE` adaugă paginare SQL pentru **utilizatori** și pentru **prietenii unui utilizator**.

## Pregătire

1. Deschide proiectul în IntelliJ pe folderul care conține `build.gradle.kts` și selectează **Gradle JVM: Java 17**.
2. Pornește PostgreSQL 17. Dacă nu există baza de date `socialnetwork`, creeaz-o în pgAdmin și rulează `sql/socialnetwork.sql`. Scriptul nu șterge datele existente.
3. Deschide `src/main/resources/config.properties` și completează **doar local** parola PostgreSQL; fișierul este exclus prin `.gitignore`. Exemplul versionabil este `config.example.properties`.
4. Configurează:
   ```properties
   repository.type=DATABASE
   db.url=jdbc:postgresql://localhost:5432/socialnetwork
   db.user=postgres
   db.password=PAROLA_TA_LOCALA
   paging.pageSize=3
   ```
   Setarea `paging.pageSize` trebuie să fie **pozitivă**. Este citită numai în modul DATABASE.
5. Rulează `Main.java` din IntelliJ sau `gradlew.bat run` din terminalul proiectului. Pentru compilare și verificări, rulează `gradlew.bat build`.

## Comenzi în consolă

| Comandă | Efect în modul DATABASE |
|---|---|
| `users` | Începe lista paginată a utilizatorilor, de la prima pagină |
| `friends ID` | Începe lista paginată a prietenilor utilizatorului `ID` |
| `next` | Afișează pagina următoare a listei active |
| `prev` | Afișează pagina anterioară |
| `page NUMAR` | Deschide o pagină direct, numerotată de la **1** |
| `add-user Ana Pop` | Adaugă utilizator cu ID generat automat |
| `update-user ID Ana Ionescu` | Actualizează numele, păstrează ID-ul |
| `remove-user ID` | Șterge utilizatorul și prieteniile lui (CASCADE) |
| `add-friend ID1 ID2` | Adaugă prietenie între două ID-uri existente |
| `remove-friend ID1 ID2` | Șterge prietenia |
| `friendships`, `communities`, `community ID`, `most-social`, `help`, `exit` | Funcționalități păstrate din Lab 5 |

Afișarea este de forma `Pagina 1 din 3 | Total: 7`. `next`/`prev` folosesc ultima listă deschisă cu `users` sau `friends ID`. Numărul total se recitește din SQL când se afișează o pagină; după operațiile CRUD, pagina activă se reîmprospătează. `page 999` ilustrează cerința că **o pagină după ultima este goală**, fără excepție. La o listă goală interfața afișează `Pagina 1 din 1 | Total: 0` pentru a oferi o pagină vizuală, deși `Page.totalPages()` întoarce matematic `0`.

În MEMORY/FILE, `users` continuă să listeze toți utilizatorii, iar paginarea SQL nu este activă. Sintaxa veche pentru adăugare `add-user ID PRENUME NUME` se păstrează în aceste moduri.

## Implementarea cerințelor

### 1. Modelul de paginare (`util.paging`)

`Pageable(int pageNumber, int pageSize)` validează `pageNumber >= 0` și `pageSize > 0`. Indicele paginii este **0-based în Java** și **1-based în UI**. Metoda `offset()` calculează un `long`, evitând depășirea tipului `int`.

`Page<E>(List<E> elementsOnPage, long totalNumberOfElements)` este imutabil și conține **atât pagina curentă, cât și totalul tuturor rândurilor**, folosit pentru `Pagina x din y`. `PagingRepository<ID,E>` extinde `Repository<ID,E>` și declară `findAllOnPage(Pageable)`.

Pentru paginarea prietenilor există și interfața `PagingFriendshipRepository` (extinde `Repository<FriendshipId,Friendship>`), ca Service să nu depindă direct de implementarea PostgreSQL. Aceasta declară `Page<User> findFriendsOnPage(Long userId, Pageable pageable)`.

### 2. `UtilizatorDbRepository.findAllOnPage()`

Folosește **o singură conexiune JDBC**, două `PreparedStatement` și două interogări:

```sql
select count(*) from users;
select id, first_name, last_name from users order by id limit ? offset ?;
```

`LIMIT` primește `pageSize`, iar `OFFSET` primește `pageNumber * pageSize`. `ORDER BY id` face ordinea stabilă între pagini. Nu se încarcă toți utilizatorii în memoria Java pentru paginare. O pagină peste final produce `Page` cu listă goală și totalul corect.

### 3. `PrietenieDbRepository.findFriendsOnPage()`

Interogarea de pagină face un **JOIN cu `users`**, tratează ambele orientări ale prieteniei și aplică `ORDER BY ... LIMIT ... OFFSET ...` direct în PostgreSQL:

```sql
select u.id, u.first_name, u.last_name
from friendships f
join users u on ((f.id1 = ? and u.id = f.id2)
              or (f.id2 = ? and u.id = f.id1))
order by u.id limit ? offset ?;
```

Pentru total se execută separat `select count(*) from friendships where id1 = ? or id2 = ?` pe **aceeași conexiune**. Fiecare rezultat este un obiect `User` (prietenul persoanei căutate), nu o simplă pereche de ID-uri. `PreparedStatement` previne concatenarea nesigură a valorilor în SQL.

### 4. Service și UI

`SocialNetworkService` adaugă metodele `supportsPaging()`, `getUsersOnPage(Pageable)` și `getFriendsOnPage(long, Pageable)`. Pentru prieteni verifică existența utilizatorului. `ConsoleUI` doar apelează Service și afișează date; **nu conține SQL**. `RepositoryFactory` citește `paging.pageSize`, iar `Main` transmite mărimea către UI când este selectat DATABASE.

Am păstrat și comanda `update-user` introdusă după arhiva originală Lab 5, prin metoda `SocialNetworkService.updateUser()`.

## Testare și demonstrație

- **`gradlew.bat build`**: compilează și rulează `Lab3Tests`, `Lab4Tests`, `Lab5Tests`, `Lab6Tests` prin task-uri Gradle `JavaExec`. Verificări fără DB: **59 + 54 + 17 + 38 = 168**.
- **`gradlew.bat lab6DatabaseTest`**: test PostgreSQL **opțional, rulat separat**, care verifică LIMIT/OFFSET, JOIN-ul de prieteni, numărul total, paginile goale, adăugarea/ștergerea și `ON DELETE CASCADE`. Testul creează cinci utilizatori temporari și îi șterge la final. Necesită PostgreSQL pornit și parola locală completată.
- **`gradlew.bat lab5DatabaseTest`**: test JDBC Lab 5, păstrat.
- **`gradlew.bat javadoc`**: generează JavaDoc-ul în `build/docs/javadoc/index.html`. În arhivă este inclusă și o copie HTML la `docs/javadoc/index.html`.

Pentru o demonstrație clară, configurează `paging.pageSize=2`, creează mai mulți utilizatori, verifică `users → next → prev → page 99`, creează prietenii pentru unul dintre ei și verifică `friends ID → next → prev`. Demonstrează un utilizator nou fără prieteni, apoi șterge unul dintre utilizatori și urmărește **recalcularea numărului de pagini**. Poți verifica datele în pgAdmin prin:

```sql
select * from users order by id;
select * from friendships order by id1, id2;
```

**Notă despre verificare:** codul și testele fără DB au fost rulate local pentru generarea acestei arhive. Nu am acces la serverul PostgreSQL din laptopul tău, deci testul `lab6DatabaseTest` trebuie rulat acolo înainte de predare. Nu face `DROP TABLE` pe date importante.

## Git

Arhiva include un repository Git local cu un commit Lab 5 și un commit separat pentru Lab 6. Configurația cu parola reală rămâne ignorată (`src/main/resources/config.properties`); modelul fără parolă este versionat. Dacă folosești deja un alt repository Git pentru facultate, copiază **fișierele sursă Lab 6** în acel repository, fără să înlocuiești istoricul lui `.git`.
