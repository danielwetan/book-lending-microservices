create table books (
    id               bigserial    primary key,
    title            varchar(500) not null,
    author           varchar(300) not null,
    isbn             varchar(13)  not null,
    total_copies     integer      not null,
    available_copies integer      not null,
    created_at       timestamptz  not null,
    updated_at       timestamptz  not null,
    constraint uq_books_isbn unique (isbn),
    constraint ck_books_total_copies_positive check (total_copies > 0),
    constraint ck_books_available_not_negative check (available_copies >= 0),
    constraint ck_books_available_within_total check (available_copies <= total_copies)
);

create index idx_books_available on books (id) where available_copies > 0;
