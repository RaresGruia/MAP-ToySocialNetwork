-- Lab 5 schema. Run in the socialnetwork database in pgAdmin.
-- Safe to rerun on an existing schema; it does not delete stored data.
create table if not exists users (
    id bigint generated always as identity primary key,
    first_name varchar(40) not null,
    last_name varchar(40) not null
);

create table if not exists friendships (
    id1 bigint not null references users(id) on delete cascade,
    id2 bigint not null references users(id) on delete cascade,
    friends_from timestamp not null,
    primary key (id1, id2),
    check (id1 < id2)
);
