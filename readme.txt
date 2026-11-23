MAP ToySocialNetwork - Laboratorul 6 - 2026/2027
================================================

CONTINUARE LAB 5: am pastrat CRUD JDBC, ID-urile generate de PostgreSQL,
ON DELETE CASCADE, validarea, comunitatile si modurile MEMORY/FILE.
Am adaugat doar paginarea solicitata in modul repository.type=DATABASE.

CONFIGURARE: src/main/resources/config.properties (neversionat, parola locala).
In DB: repository.type=DATABASE si paging.pageSize=3 (sau orice numar > 0).
Model fara parola: src/main/resources/config.example.properties.

MODEL PAGINARE:
- util.paging.Pageable(pageNumber, pageSize): pagina 0-based, validare >=0 / >0;
  offset SQL = (long)pageNumber * pageSize.
- util.paging.Page<E>(elementsOnPage, totalNumberOfElements): rezultat imutabil;
  totalPages(pageSize) calculeaza numarul de pagini fara a incarca toate datele.
- PagingRepository<ID,E> extinde Repository<ID,E> cu findAllOnPage(Pageable).
- PagingFriendshipRepository adauga findFriendsOnPage(userId, Pageable) pentru
  a pastra un contract abstract si in Service.

REPOSITORY JDBC:
- UtilizatorDbRepository: select ... from users order by id limit ? offset ?;
  select count(*) executat pe ACEEASI conexiune JDBC. Cu PreparedStatement.
- PrietenieDbRepository: un SELECT cu JOIN users, id1=? sau id2=?, ORDER BY,
  LIMIT si OFFSET direct in SQL; count(*) separat pentru numarul total.
  Rezultatul este Page<User>, nu Page<Friendship>.
- NU incarcam intregul tabel si apoi nu filtram cu subList in Java.
- pageNumber < 0 si pageSize <= 0: IllegalArgumentException.
  Pagina de dupa ultima: lista goala, totalNumberOfElements neschimbat.
- Erorile SQL devin RepositoryException cu cauza; conexiunile si ResultSet
  se inchid prin try-with-resources.

SERVICE/UI:
- Service: supportsPaging(), getUsersOnPage(), getFriendsOnPage().
  Service verifica existenta utilizatorului inainte de lista de prieteni.
- Main citeste marimea paginii prin RepositoryFactory.getPageSize(); doar DB.
- ConsoleUI: users (paginat in DB), friends ID, next, prev, page NUMAR.
  Paginile sunt 0-based in Java, dar afisate 1-based: "Pagina x din y".
  Numarul de pagini se recalculeaza din DB; dupa adaugari/stergere
  pagina curenta este actualizata. Utilizator fara prieteni => pagina goala.
- Comanda update-user ID PRENUME NUME adaugata, pe langa Lab 5.
- MEMORY/FILE: 'users' arata in continuare lista completa; SQL paging numai DB.
- ConsoleUI NU contine SQL; acesta ramane exclusiv in repository-uri.

JAVADOC: comentarii in engleza; generare prin Gradle 'javadoc', apoi
build/docs/javadoc/index.html. In ZIP este si docs/javadoc/index.html.

TESTE: Gradle build ruleaza regresiile Lab3/Lab4/Lab5/Lab6 (59+54+17+38
verificari fara DB). Lab6DatabaseTests se ruleaza separat pe PostgreSQL local
prin task-ul 'lab6DatabaseTest'. Testeaza paginile, numarul total, JOIN-ul,
pagina peste final, utilizator fara prieteni, insert/delete si CASCADE.

DEMONSTRATIE: in DATABASE, setati paging.pageSize=2 si rulati:
users / next / prev / page 999 / add-user Ana Pop / users / friends ID /
add-friend ID1 ID2 / friends ID1 / remove-friend ID1 ID2 / friends ID1.
Folositi ID-urile generate REAL de DB si verificati in pgAdmin.

GIT: codul este o continuare a commit-ului Lab 5, cu un commit nou Lab 6.
Fisierul config.properties ramane ignorat de Git, fara parola reala.
