insert into loans (book_id, member_id, borrowed_at, due_date, returned_at, created_at, updated_at) values
    (1, 1, now() - interval '3 days',  current_date + 11, null,                      now(), now()),
    (2, 2, now() - interval '20 days', current_date - 6,  null,                      now(), now()),
    (3, 1, now() - interval '40 days', current_date - 26, now() - interval '30 days', now(), now());
