-- A spending category's monthly budget. Null means none; it applies to every month.

alter table categories
    add column monthly_limit numeric(19, 2),
    add constraint ck_categories_monthly_limit check (monthly_limit > 0);
