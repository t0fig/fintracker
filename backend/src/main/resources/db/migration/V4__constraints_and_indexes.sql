alter table tags        rename column account to account_id;
alter table transactions rename column account to account_id;
alter table repetitions rename column account to account_id;

alter table tags     add constraint uq_tags_account_name   unique (account_id, name);
alter table accounts add constraint uq_accounts_owner_name unique (owner_id, name);

create index ix_transactions_account_date   on transactions (account_id, date desc, id desc);
create index ix_tag_transaction_transaction on tag_transaction (transaction_id);
create index ix_repetitions_account         on repetitions (account_id);

alter table users
    alter column keycloak_id set not null,
    alter column username    set not null;
alter table accounts
    alter column name     set not null,
    alter column owner_id set not null;
alter table tags
    alter column name       set not null,
    alter column account_id set not null;
-- account_id stays nullable: a repetition's template is stored here without an account.
alter table transactions
    alter column name        set not null,
    alter column description set not null,
    alter column category    set not null,
    alter column amount      set not null,
    alter column date        set not null;
alter table repetitions
    alter column start_date              set not null,
    alter column account_id              set not null,
    alter column transaction_id          set not null,
    alter column repetition_end_id       set not null,
    alter column repetition_frequency_id set not null;
alter table repetition_end_date  alter column end_date set not null;
alter table repetition_frequency alter column value    set not null;

alter table repetition_end_afterxtimes add constraint ck_repetition_times_positive check (times > 0);
alter table repetition_frequency       add constraint ck_repetition_value_positive check (value > 0);
