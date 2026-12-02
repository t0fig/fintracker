-- The earliest day a recurring item can next add a transaction, so reading an account looks up
-- the due items instead of loading every one. Null means it has ended. A value may be early,
-- never late: the next materialization replaces it with the exact date.

alter table repetitions add column next_due_date date;

update repetitions
set next_due_date = coalesce(last_occurrence_date + 1, start_date);

create index ix_repetitions_account_next_due on repetitions (account_id, next_due_date);
