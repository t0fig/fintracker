package me.t0fig.fintracker.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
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
  private final Validator validator;
  private final Clock clock;

  public RepetitionService(
      RepetitionQueries repetitionQueries,
      TransactionQueries transactionQueries,
      TransactionWriter transactionWriter,
      TagService tagService,
      CategoryService categoryService,
      AccountLocks accountLocks,
      Validator validator,
      Clock clock) {
    this.repetitionQueries = repetitionQueries;
    this.transactionQueries = transactionQueries;
    this.transactionWriter = transactionWriter;
    this.tagService = tagService;
    this.categoryService = categoryService;
    this.accountLocks = accountLocks;
    this.validator = validator;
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
    Transaction template = repetition.getTransaction();
    validate(template);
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
    Transaction template = changes.getTransaction();
    validate(template);
    categoryService.resolve(account, template);
    repetitionQueries.update(
        stored, changes, tagService.resolve(account.getId(), template.getTags()));
    materializeById(id);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    repetitionQueries.delete(getByIdAndAccount(id, account).getId());
  }

  public void catchUp(Account account) {
    for (Repetition repetition : repetitionQueries.all(account)) {
      if (repetition.isDueBy(repetition.today(clock))) {
        materializeById(repetition.getId());
      }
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
    LocalDate lastOccurrence = repetition.getLastOccurrenceDate();
    List<LocalDate> dates =
        repetition.getRepeatingDates(repetition.today(clock)).stream()
            .filter(date -> lastOccurrence == null || date.isAfter(lastOccurrence))
            .toList();
    if (dates.isEmpty()) {
      return;
    }
    Set<String> recorded =
        transactionQueries.matchKeys(repetition.getAccountId(), dates.getFirst(), dates.getLast());
    List<Transaction> occurrences =
        dates.stream()
            .map(date -> repetition.getTransaction().occurrenceOn(date))
            .filter(occurrence -> !recorded.contains(occurrence.matchKey()))
            .toList();
    Map<String, Long> tagIds =
        tagService.resolve(repetition.getAccountId(), repetition.getTransaction().getTags());
    transactionWriter.insertAll(repetition.getAccountId(), occurrences, tagIds);
    repetitionQueries.recordOccurrence(repetition, dates.getLast());
  }

  private void validate(Transaction template) {
    Set<ConstraintViolation<Transaction>> violations = validator.validate(template);
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
  }
}
