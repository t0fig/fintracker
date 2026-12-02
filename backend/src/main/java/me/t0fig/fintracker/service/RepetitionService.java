package me.t0fig.fintracker.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountLocks;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.TransactionWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RepetitionService {

  private final RepetitionQueries repetitionQueries;
  private final TransactionQueries transactionQueries;
  private final TransactionWriter transactionWriter;
  private final TagService tagService;
  private final CategoryService categoryService;
  private final AccountLocks accountLocks;
  private final Clock clock;

  public RepetitionService(
      RepetitionQueries repetitionQueries,
      TransactionQueries transactionQueries,
      TransactionWriter transactionWriter,
      TagService tagService,
      CategoryService categoryService,
      AccountLocks accountLocks,
      Clock clock) {
    this.repetitionQueries = repetitionQueries;
    this.transactionQueries = transactionQueries;
    this.transactionWriter = transactionWriter;
    this.tagService = tagService;
    this.categoryService = categoryService;
    this.accountLocks = accountLocks;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<Repetition> getRepetitions(Account account) {
    return repetitionQueries.all(account);
  }

  @Transactional(readOnly = true)
  public Repetition getByIdAndAccount(Long id, Account account) {
    return repetitionQueries
        .byId(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Repetition with id %d not found!", id)));
  }

  public Long add(Account account, Repetition repetition) {
    RecurringTemplate template = repetition.getTemplate();
    categoryService.resolve(account, template);
    repetition.setAccountId(account.getId());
    Long id =
        repetitionQueries.insert(
            repetition, tagService.resolve(account.getId(), template.getTags()));
    materializeById(id);
    return id;
  }

  public void updateByIdAndAccount(Long id, Account account, Repetition changes) {
    Repetition stored = getByIdAndAccount(id, account);
    RecurringTemplate template = changes.getTemplate();
    categoryService.resolve(account, template);
    repetitionQueries.update(
        stored, changes, tagService.resolve(account.getId(), template.getTags()));
    materializeById(id);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    repetitionQueries.delete(getByIdAndAccount(id, account).getId());
  }

  public void catchUp(Account account) {
    for (Long id : repetitionQueries.dueIds(account, account.today(clock))) {
      materializeById(id);
    }
  }

  public void materializeById(Long id) {
    repetitionQueries
        .byId(id)
        .ifPresent(unlocked -> {
          accountLocks.lockUntilCommit(unlocked.getAccountId());
          repetitionQueries.byId(id).ifPresent(this::materialize);
        });
  }

  private void materialize(Repetition repetition) {
    LocalDate today = repetition.today(clock);
    LocalDate lastOccurrence = repetition.getLastOccurrenceDate();
    LocalDate nextDue = repetition.nextDateAfter(today).orElse(null);
    List<LocalDate> dates =
        repetition.getRepeatingDates(today).stream()
            .filter(date -> lastOccurrence == null || date.isAfter(lastOccurrence))
            .toList();
    if (dates.isEmpty()) {
      if (!Objects.equals(nextDue, repetition.getNextDueDate())) {
        repetitionQueries.recordProgress(repetition, lastOccurrence, nextDue);
      }
      return;
    }
    Set<String> recorded =
        transactionQueries.matchKeys(repetition.getAccountId(), dates.getFirst(), dates.getLast());
    List<Transaction> occurrences =
        dates.stream()
            .map(date -> repetition.getTemplate().occurrenceOn(date))
            .filter(occurrence -> !recorded.contains(occurrence.matchKey()))
            .toList();
    Map<String, Long> tagIds =
        tagService.resolve(repetition.getAccountId(), repetition.getTemplate().getTags());
    transactionWriter.insertAll(repetition.getAccountId(), occurrences, tagIds);
    repetitionQueries.recordProgress(repetition, dates.getLast(), nextDue);
  }
}
