-- The user's time zone decides "today"; deleting a user or an account removes what it owns.

alter table users add column time_zone varchar(64) not null default 'UTC';

alter table accounts
    drop constraint fk_accounts_owner,
    add constraint fk_accounts_owner foreign key (owner_id) references users on delete cascade;
alter table tags
    drop constraint fk_tags_account,
    add constraint fk_tags_account foreign key (account_id) references accounts on delete cascade;
alter table categories
    drop constraint fk_categories_account,
    add constraint fk_categories_account
        foreign key (account_id) references accounts on delete cascade;
alter table transactions
    drop constraint fk_transactions_account,
    add constraint fk_transactions_account
        foreign key (account_id) references accounts on delete cascade;
alter table repetitions
    drop constraint fk_repetition_account,
    add constraint fk_repetition_account
        foreign key (account_id) references accounts on delete cascade;
alter table tag_transaction
    drop constraint fk_tag_transaction_tag,
    add constraint fk_tag_transaction_tag foreign key (tag_id) references tags on delete cascade,
    drop constraint fk_tag_transaction_transaction,
    add constraint fk_tag_transaction_transaction
        foreign key (transaction_id) references transactions on delete cascade;

-- A repetition's template has no account, so it goes with its repetition.
create function delete_repetition_template() returns trigger language plpgsql as $$
begin
    delete from transactions where id = old.transaction_id;
    return old;
end;
$$;

create trigger repetitions_delete_template
    after delete on repetitions
    for each row execute function delete_repetition_template();
