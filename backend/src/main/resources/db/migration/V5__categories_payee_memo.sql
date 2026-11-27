create sequence categories_seq start with 1 increment by 50;

create table categories (
    id         bigint       not null primary key,
    account_id bigint       not null,
    name       varchar(255) not null,
    group_name varchar(255) not null,
    kind       varchar(255) not null check (kind in ('INCOME', 'EXPENSE')),
    color      varchar(255) not null,
    icon       varchar(16)  not null,
    position   integer      not null,
    constraint fk_categories_account      foreign key (account_id) references accounts,
    constraint uq_categories_account_name unique (account_id, name)
);

alter table transactions rename column name        to payee;
alter table transactions rename column description to memo;
alter table transactions rename column category    to type;
alter table transactions
    add column category_id bigint,
    add constraint fk_transactions_category
        foreign key (category_id) references categories on delete set null;
create index ix_transactions_category on transactions (category_id);

alter table accounts add column currency varchar(3) not null default 'USD';

insert into categories (id, account_id, name, group_name, kind, color, icon, position)
select nextval('categories_seq'), a.id, d.name, d.group_name, d.kind, d.color, d.icon, d.position
from accounts a
cross join (values
    ('Salary',           'Income',    'INCOME',  'EMERALD', '💼', 0),
    ('Side income',      'Income',    'INCOME',  'TEAL',    '🧾', 1),
    ('Other income',     'Income',    'INCOME',  'LIME',    '💰', 2),
    ('Rent',             'Housing',   'EXPENSE', 'INDIGO',  '🏠', 3),
    ('Utilities',        'Housing',   'EXPENSE', 'VIOLET',  '💡', 4),
    ('Groceries',        'Food',      'EXPENSE', 'AMBER',   '🛒', 5),
    ('Eating out',       'Food',      'EXPENSE', 'ORANGE',  '🍽️', 6),
    ('Public transport', 'Transport', 'EXPENSE', 'SKY',     '🚆', 7),
    ('Car',              'Transport', 'EXPENSE', 'CYAN',    '⛽', 8),
    ('Subscriptions',    'Leisure',   'EXPENSE', 'PINK',    '🎧', 9),
    ('Entertainment',    'Leisure',   'EXPENSE', 'FUCHSIA', '🎬', 10),
    ('Shopping',         'Leisure',   'EXPENSE', 'ROSE',    '🛍️', 11),
    ('Health',           'Other',     'EXPENSE', 'RED',     '💊', 12),
    ('Fees',             'Other',     'EXPENSE', 'SLATE',   '🏦', 13)
) as d(name, group_name, kind, color, icon, position)
order by a.id, d.position;
