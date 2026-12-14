LAB 8: Rapoarte R1-R4, CererePrietenieService, teste JUnit/Mockito.
Vezi README_LAB8.md pentru rulare si upgrade.

LABORATOR 7 - MAP - ToySocialNetwork (peste Lab 6)

DESCHIDERE: dezarhiveaza ZIP, Open in IntelliJ directorul interior MAP_ToySocialNetwork_Lab7.
1. Porneste PostgreSQL (baza socialnetwork din Lab 5/6).
2. PgAdmin -> socialnetwork -> Query Tool -> ruleaza sql/lab7_friend_requests.sql.
3. Editeaza src/main/resources/config.properties: repository.type=DATABASE,
   paging.pageSize=3, db.password=PAROLA_TA_REALĂ (nu trimite parola in Git).
4. IntelliJ -> Gradle -> Tasks -> build -> build.
5. IntelliJ -> Gradle -> Tasks -> application -> run.
   Aplicatia GUI porneste din ro.ubb.map.app.StartApplication, NU din Main (consola veche).

FUNCTII: TableView paginat, adauga/modifica/sterge (dialog + confirmare),
selectare utilizator curent, paginare prieteni, cereri primite/trimise,
PENDING -> APPROVED (tranzactie inserare prietenie + status) sau REJECTED.
Validare in Service, JDBC in Repository, observatori actualizeaza ObservableList.

SQL: sql/lab7_friend_requests.sql (id identity, FK CASCADE, status check,
      unicitate partiala pereche cat timp cererea este PENDING).

DEMONSTRATIE: selectezi A, trimiti spre B -> PENDING. Selectezi B,
accepti -> APPROVED; A si B apar ca prieteni amandoi.
Cerere duplicata -> mesaj; cerere spre sine -> mesaj; refuz -> REJECTED.
In pgAdmin: select * from friend_requests order by id desc;
             select * from friendships order by id1, id2;

JAVA DOC: Gradle -> documentation -> javadoc, deschide build/docs/javadoc/index.html.
TESTE: Gradle -> verification -> lab7Regression (fara DB), lab7DatabaseTest (cu DB).
IMPORTANT: Gradle JavaFX + DB nu se poate rula aici fara downloaduri si baza ta.
Vezi README.md pentru arhitectura, pasi si fiecare fisier modificat.
