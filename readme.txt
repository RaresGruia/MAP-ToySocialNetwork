MAP ToySocialNetwork - Laboratorul 5 - 2026/2027
================================================

Proiect Gradle/Java 17. Tabele PostgreSQL: users(id identity, first_name, last_name),
friendships(id1,id2,friends_from) cu PK compus, CHECK(id1<id2), FK ON DELETE CASCADE.
Scriptul SQL: sql/socialnetwork.sql (nu sterge date).

CONFIG: src/main/resources/config.properties; setati parola PostgreSQL reala local.
Exemplu sigur pentru Git: config.example.properties. Configul local este in .gitignore.
Moduri repository.type=MEMORY, FILE sau DATABASE. Schimbarea se face DOAR din config.

ID USER: DB genereaza ID-ul. In DATABASE comanda este: add-user Ana Pop.
Repository-ul recupereaza cheia prin getGeneratedKeys() si o atribuie cu User.setId().
ConsoleUI afiseaza ID-ul real. In MEMORY/FILE se pastreaza add-user 10 Ana Pop.

JDBC: PreparedStatement cu ?, Connection/Statement/ResultSet inchise automat;
SQLException este impachetata in RepositoryException cu cauza, fara stack trace in UI.
CRUD ambele repo: findOne, findAll, save, update, delete. Update absent -> entity,
delete absent -> null. findOne absent -> null (contract Lab 4 pastrat).

STERGERE: pentru DATABASE folosim ON DELETE CASCADE in PostgreSQL (alegere
justificata prin atomicitatea unei singure stergeri si referinte valide). Pentru FILE
si MEMORY Service pastreaza stergerea prieteniilor si compensarea erorilor.

JAVA DOC: actualizat; HTML generat in docs/javadoc/index.html.
TESTE: Lab3Tests (59), Lab4Tests (54), Lab5Tests (17) trecute fara PostgreSQL.
Testul cu DB real se ruleaza pe laptop, Gradle task lab5DatabaseTest.
Gradle build ruleaza testele main-based prin task-urile lab3Regression,
lab4Regression si lab5Regression; task-ul test conventional (JUnit) este dezactivat.

DEMO: adaugare cu ID generat, prietenii, select SQL in pgAdmin, date dupa
repornire, cascade, schimbare repository.type, nume O'Neil, server oprit.
Atentie: nu rula DROP TABLE users pe date reale.

Consultati README.md si GHID_PREZENTARE_LAB5.md pentru toate detaliile.
