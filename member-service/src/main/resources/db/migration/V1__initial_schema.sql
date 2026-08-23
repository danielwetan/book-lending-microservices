create table members (
    id         bigserial    primary key,
    name       varchar(200) not null,
    email      varchar(320) not null,
    created_at timestamptz  not null,
    updated_at timestamptz  not null
);

create unique index uq_members_email_lower on members (lower(email));
