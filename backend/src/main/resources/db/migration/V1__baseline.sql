-- Baseline of the Hibernate-generated schema, plus check (amount > 0) to match the API rule.

create sequence users_seq start with 1 increment by 50;
create sequence accounts_seq start with 1 increment by 50;
create sequence tags_seq start with 1 increment by 50;
create sequence transactions_seq start with 1 increment by 50;
create sequence repetition_seq start with 1 increment by 50;
create sequence repetition_end_seq start with 1 increment by 50;
create sequence repetition_frequency_seq start with 1 increment by 50;

create table users (
    id                 bigint       not null primary key,
    keycloak_id        varchar(255) unique,
    username           varchar(255),
    current_account_id bigint       unique
);

create table accounts (
    id       bigint       not null primary key,
    name     varchar(255),
    owner_id bigint
);

create table tags (
    id      bigint       not null primary key,
    name    varchar(255),
    account bigint
);

create table transactions (
    id          bigint         not null primary key,
    name        varchar(255),
    description varchar(255),
    category    varchar(255)   check (category in ('INCOME', 'EXPENSE')),
    amount      numeric(19, 2) check (amount > 0),
    date        date,
    account     bigint
);

create table tag_transaction (
    tag_id         bigint not null,
    transaction_id bigint not null,
    primary key (tag_id, transaction_id)
);

create table repetition_end (
    id   integer     not null primary key,
    type varchar(31) not null
);
create table repetition_end_never      (id integer not null primary key);
create table repetition_end_date       (id integer not null primary key, end_date date);
create table repetition_end_afterxtimes (id integer not null primary key, times integer not null);

create table repetition_frequency (
    id        integer      not null primary key,
    type      varchar(31)  not null,
    frequency varchar(255),
    value     integer
);
create table repetition_frequency_days   (id integer not null primary key);
create table repetition_frequency_weeks  (id integer not null primary key);
create table repetition_frequency_months (id integer not null primary key);
create table repetition_frequency_years  (id integer not null primary key);

create table repetition (
    id                      bigint  not null primary key,
    start_date              date,
    last_occurrence_date    date,
    account                 bigint,
    transaction_id          bigint  unique,
    repetition_end_id       integer unique,
    repetition_frequency_id integer unique
);

alter table users       add constraint fk_users_current_account foreign key (current_account_id) references accounts;
alter table accounts    add constraint fk_accounts_owner        foreign key (owner_id)           references users;
alter table tags        add constraint fk_tags_account          foreign key (account)            references accounts;
alter table transactions add constraint fk_transactions_account foreign key (account)            references accounts;

alter table tag_transaction add constraint fk_tag_transaction_tag         foreign key (tag_id)         references tags;
alter table tag_transaction add constraint fk_tag_transaction_transaction foreign key (transaction_id) references transactions;

alter table repetition_end_never       add constraint fk_repetition_end_never_base     foreign key (id) references repetition_end;
alter table repetition_end_date        add constraint fk_repetition_end_date_base      foreign key (id) references repetition_end;
alter table repetition_end_afterxtimes add constraint fk_repetition_end_afterxtimes_base foreign key (id) references repetition_end;

alter table repetition_frequency_days   add constraint fk_repetition_frequency_days_base   foreign key (id) references repetition_frequency;
alter table repetition_frequency_weeks  add constraint fk_repetition_frequency_weeks_base  foreign key (id) references repetition_frequency;
alter table repetition_frequency_months add constraint fk_repetition_frequency_months_base foreign key (id) references repetition_frequency;
alter table repetition_frequency_years  add constraint fk_repetition_frequency_years_base  foreign key (id) references repetition_frequency;

alter table repetition add constraint fk_repetition_account   foreign key (account)                 references accounts;
alter table repetition add constraint fk_repetition_transaction foreign key (transaction_id)        references transactions;
alter table repetition add constraint fk_repetition_end       foreign key (repetition_end_id)       references repetition_end;
alter table repetition add constraint fk_repetition_frequency foreign key (repetition_frequency_id) references repetition_frequency;
