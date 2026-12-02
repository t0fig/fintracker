-- jOOQ asks for one id per row, so the step of 50 that Hibernate's pooled ids needed wasted 49.

alter sequence users_seq increment by 1;
alter sequence accounts_seq increment by 1;
alter sequence categories_seq increment by 1;
alter sequence tags_seq increment by 1;
alter sequence transactions_seq increment by 1;
alter sequence repetitions_seq increment by 1;
