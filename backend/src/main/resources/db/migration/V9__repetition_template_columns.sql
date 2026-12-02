-- A recurring item's template moves from a transaction row without an account onto the item,
-- so every transaction belongs to an account.

alter table repetitions
    add column payee       varchar(255),
    add column memo        varchar(255),
    add column type        varchar(255),
    add column amount      numeric(19, 2),
    add column category_id bigint;

update repetitions r
set payee       = t.payee,
    memo        = coalesce(t.memo, ''),
    type        = t.type,
    amount      = t.amount,
    category_id = t.category_id
from transactions t
where t.id = r.transaction_id;

alter table repetitions
    alter column payee  set not null,
    alter column memo   set not null,
    alter column type   set not null,
    alter column amount set not null,
    add constraint ck_repetitions_type check (type in ('INCOME', 'EXPENSE')),
    add constraint ck_repetitions_amount check (amount > 0),
    add constraint fk_repetitions_category
        foreign key (category_id) references categories on delete set null;

create table repetition_tags (
    repetition_id bigint not null,
    tag_id        bigint not null,
    primary key (repetition_id, tag_id),
    constraint fk_repetition_tags_repetition
        foreign key (repetition_id) references repetitions on delete cascade,
    constraint fk_repetition_tags_tag foreign key (tag_id) references tags on delete cascade
);

insert into repetition_tags (repetition_id, tag_id)
select r.id, tt.tag_id
from repetitions r
         join tag_transaction tt on tt.transaction_id = r.transaction_id;

drop trigger repetitions_delete_template on repetitions;
drop function delete_repetition_template();

alter table repetitions drop column transaction_id;

delete from transactions where account_id is null;
alter table transactions alter column account_id set not null;
