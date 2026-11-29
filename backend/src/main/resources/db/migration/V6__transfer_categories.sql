alter table categories drop constraint categories_kind_check;
alter table categories
    add constraint categories_kind_check check (kind in ('INCOME', 'EXPENSE', 'TRANSFER'));

insert into categories (id, account_id, name, group_name, kind, color, icon, position)
select nextval('categories_seq'), a.id, 'Transfers', 'Other', 'TRANSFER', 'BLUE', '🔁',
       coalesce((select max(c.position) + 1 from categories c where c.account_id = a.id), 0)
from accounts a
where not exists (select 1 from categories c where c.account_id = a.id and c.name = 'Transfers')
order by a.id;
