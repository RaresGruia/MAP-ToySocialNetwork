# Pregătire pentru prezentare – Laboratorul 5 MAP

## 1. Tabelele PostgreSQL (1,5p)
**Deschide:** `sql/socialnetwork.sql`, apoi pgAdmin 4 → socialnetwork → Tables.

**Spune:** „Am creat `users` cu ID `generated always as identity` și `friendships` cu cheia compusă `(id1,id2)`. Constrângerea `check (id1 < id2)` împiedică relațiile cu ID-uri inversate. Cheile străine către `users(id)` au `on delete cascade`, astfel încât prieteniile dispar automat la ștergerea unui utilizator.”

## 2. Repository-urile JDBC (4p)
**Deschide:** `UtilizatorDbRepository.java`, `PrietenieDbRepository.java`.

**Spune:** „Am implementat `findAll`, `findOne`, `save`, `update` și `delete`. Deschid `Connection` prin `DriverManager`, execut SQL parametrizat cu `PreparedStatement`, citesc cu `ResultSet`. `executeQuery` este pentru SELECT, `executeUpdate` pentru INSERT/UPDATE/DELETE. Try-with-resources închide automat resursele.”

**Arată:** `UtilizatorDbRepository.save()`:

```java
String sql = "insert into users (first_name, last_name) values (?, ?)";
PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
statement.setString(1, entity.getFirstName());
statement.setString(2, entity.getLastName());
statement.executeUpdate();
ResultSet keys = statement.getGeneratedKeys();
entity.setId(keys.getLong(1)); // dupa keys.next() si validarea valorii
```

În codul complet resursele sunt închise prin try-with-resources și se verifică `keys.next()` înainte de `getLong`.

**Explică ID-ul:** „Creez `User` fără ID, îl validez, fac INSERT, PostgreSQL generează ID-ul, îl citesc și îl atribui prin `setId()`. Service returnează utilizatorul, ConsoleUI afișează ID-ul.”

**La `update`:** un `executeUpdate()` care afectează 0 rânduri înseamnă ID inexistent și metoda returnează argumentul. **La `delete`:** citește întâi utilizatorul, îl șterge și îl returnează; ID inexistent → null.

**La prietenii:** `setTimestamp(3, Timestamp.valueOf(entity.getDate()))` pentru `LocalDateTime`. `on conflict (id1,id2) do nothing` evită duplicatele.

## 3. Factory și configurare (1,5p)
**Deschide:** `RepositoryFactory.java`, `src/main/resources/config.example.properties`, `build.gradle.kts`.

**Spune:** „Am păstrat EnumMap cu Supplier din Lab 4, iar pentru DATABASE construiesc `UtilizatorDbRepository` și `PrietenieDbRepository` cu URL, utilizator și parolă din configurație. Nu schimb codul din Main când trec de la FILE la DATABASE. Driverul PostgreSQL este în Gradle.”

**Demonstrează:** schimbă `repository.type=DATABASE` în `FILE` și înapoi, repornește. Nu comite `config.properties` cu parola reală.

## 4. Excepții (1,5p)
**Arată:** `catch (SQLException e)` → `new RepositoryException("..." + e.getMessage(), e)`.

**Spune:** „Nu prind `Exception` generic și nu pierd cauza originală. Main și ConsoleUI afișează mesaje specifice fără stack trace. Dacă serverul este oprit, apare un mesaj clar de conectare; dacă o constrângere SQL e încălcată, JDBC produce SQLException și o transform în RepositoryException.”

## 5. JavaDoc (0,5p)
**Arată:** `@param`, `@return`, `@throws` la metodele CRUD și `docs/javadoc/index.html`.

**Spune:** „Am actualizat documentația pentru constructorii și metodele modificate și am generat HTML cu JDK.”

## 6. Demonstrație (1p)

1. În DATABASE: `users`, `add-user Ana Pop`, `add-user Andrei O'Neil`, `users`.
2. Notează **ID-urile afișate**, nu le ghici.
3. `add-friend <ID1> <ID2>`, `friendships`.
4. `select * from users; select * from friendships;` în pgAdmin.
5. Repornește aplicația → aceleași date.
6. `remove-user <ID1>`, verifică dispariția prieteniei prin ON DELETE CASCADE în pgAdmin.
7. Testează `add-friend` cu ID inexistent → eroare explicată.
8. `lab5DatabaseTest` verifică automat CRUD și cascade cu date temporare (necesită PostgreSQL pornit).
9. Testul cu server oprit sau tabel lipsă: verificare manuală atentă. **Nu șterge tabelele pe care vrei să le păstrezi.**

### Întrebări rapide

**De ce `setLong(1,id)`?** `1` e poziția primului `?` în SQL, iar `id` e valoarea transmisă separat.

**`executeQuery()` vs `executeUpdate()`?** SELECT returnează ResultSet; INSERT/UPDATE/DELETE returnează numărul de rânduri afectate.

**De ce `findOne` nu întoarce Optional?** Am păstrat contractul Lab 4 (`User` sau null), iar Service folosește `Optional.ofNullable()`.

**De ce nu ștergi prieteniile separat în DATABASE?** Cheile străine cu `ON DELETE CASCADE` le șterg automat, odată cu utilizatorul.

**De ce `config.example.properties`?** Poate fi versionat fără secret. Parola reală se pune în fișierul local `config.properties`, ignorat de Git.
