-- Hibernate derives the sequence name from the table name.
alter table repetition rename to repetitions;
alter sequence repetition_seq rename to repetitions_seq;
