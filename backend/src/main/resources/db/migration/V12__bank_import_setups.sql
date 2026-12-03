-- The column mapping of the last statement imported with a given header layout, so the next file
-- from the same bank starts from it. The layout is the separator plus the normalised header cells.

create table bank_import_setups (
    account_id bigint not null,
    layout text not null,
    mapping jsonb not null,
    updated_at timestamptz not null default now(),
    constraint pk_bank_import_setups primary key (account_id, layout),
    constraint fk_bank_import_setups_account
        foreign key (account_id) references accounts on delete cascade
);
