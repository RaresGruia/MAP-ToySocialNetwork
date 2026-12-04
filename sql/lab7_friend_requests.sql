-- Laboratorul 7 - adaugati aceasta tabela in aceeasi baza socialnetwork ca la Lab 6.
-- Nu sterge datele sau tabelele users/friendships existente.
-- Rulati TOT scriptul in pgAdmin -> socialnetwork -> Query Tool.

create table if not exists friend_requests (
    id bigint generated always as identity primary key,
    from_id bigint not null references users(id) on delete cascade,
    to_id bigint not null references users(id) on delete cascade,
    status varchar(12) not null default 'PENDING'
        check (status in ('PENDING','APPROVED','REJECTED')),
    date timestamp not null default current_timestamp,
    constraint friend_requests_distinct_users check (from_id <> to_id)
);

-- Exclude simultan mai multe cereri PENDING intre aceiasi utilizatori,
-- inclusiv daca expeditorul si destinatarul sunt inversati.
create unique index if not exists uq_friend_requests_pending_pair
on friend_requests (least(from_id, to_id), greatest(from_id, to_id))
where status = 'PENDING';

create index if not exists idx_friend_requests_received
on friend_requests(to_id, date desc, id desc);

create index if not exists idx_friend_requests_sent
on friend_requests(from_id, date desc, id desc);

-- Interogari utile pentru prezentare:
-- select * from friend_requests order by id desc;
-- select * from friendships order by id1, id2;
