create table loans (
    id          bigserial   primary key,
    book_id     bigint      not null,
    member_id   bigint      not null,
    borrowed_at timestamptz not null,
    due_date    date        not null,
    returned_at timestamptz,
    created_at  timestamptz not null,
    updated_at  timestamptz not null
);

create index idx_loans_active_by_member on loans (member_id, due_date) where returned_at is null;

create unique index uq_loans_active_member_book on loans (member_id, book_id) where returned_at is null;

create index idx_loans_book on loans (book_id);
