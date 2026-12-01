-- The frequency and the end rule move from ten one-row-per-repetition tables onto repetitions.

alter table repetitions
    add column frequency_unit  varchar(16),
    add column frequency_value integer,
    add column end_type        varchar(16),
    add column end_date        date,
    add column end_count       integer;

update repetitions r
set frequency_unit  = f.frequency,
    frequency_value = f.value
from repetition_frequency f
where f.id = r.repetition_frequency_id;

update repetitions r
set end_type  = case e.type
                    when 'RepetitionEndNever' then 'never'
                    when 'RepetitionEndDate' then 'date'
                    when 'RepetitionEndAfterXTimes' then 'count'
                end,
    end_date  = ed.end_date,
    end_count = ex.times
from repetition_end e
         left join repetition_end_date ed on ed.id = e.id
         left join repetition_end_afterxtimes ex on ex.id = e.id
where e.id = r.repetition_end_id;

alter table repetitions
    alter column frequency_unit  set not null,
    alter column frequency_value set not null,
    alter column end_type        set not null,
    add constraint ck_repetitions_frequency_unit
        check (frequency_unit in ('daily', 'weekly', 'monthly', 'yearly')),
    add constraint ck_repetitions_frequency_value check (frequency_value > 0),
    add constraint ck_repetitions_end
        check ((end_type = 'never' and end_date is null and end_count is null)
            or (end_type = 'date' and end_date is not null and end_count is null)
            or (end_type = 'count' and end_count > 0 and end_date is null));

alter table repetitions
    drop column repetition_frequency_id,
    drop column repetition_end_id;

drop table repetition_end_never, repetition_end_date, repetition_end_afterxtimes, repetition_end;
drop table repetition_frequency_days, repetition_frequency_weeks, repetition_frequency_months,
    repetition_frequency_years, repetition_frequency;
drop sequence repetition_end_seq, repetition_frequency_seq;
