package me.t0fig.fintracker.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RepetitionService {

  private final RepetitionRepository repetitionRepository;
  private final TransactionRepository transactionRepository;
  private final TagService tagService;
  private final CategoryService categoryService;
  private final Clock clock;

  public RepetitionService(
      RepetitionRepository repetitionRepository,
      TransactionRepository transactionRepository,
      TagService tagService,
      CategoryService categoryService,
      Clock clock) {
    this.clock = clock;
    this.repetitionRepository = repetitionRepository;
    this.transactionRepository = transactionRepository;
    this.tagService = tagService;
    this.categoryService = categoryService;
  }

  @Transactional(readOnly = true)
  public List<Repetition> getRepetitions(Account account) {
    return repetitionRepository.findAllByAccount(account);
  }

  @Transactional(readOnly = true)
  public Repetition getByIdAndAccount(Long id, Account account) {
    return repetitionRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Repetition with id %d not found!", id)));
  }

  public Long add(Account account, Repetition repetition) {
    Transaction template = repetition.getTransaction();
    categoryService.resolve(account, template);
    template.setTags(tagService.resolve(account, template.getTags()));
    account.addRepetition(repetition);
    Repetition saved = repetitionRepository.save(repetition);
    materialize(saved);
    return saved.getId();
  }

  public void updateByIdAndAccount(Long id, Account account, Repetition changes) {
    Repetition repetition = getByIdAndAccount(id, account);
    repetition.setStartDate(changes.getStartDate());
    repetition.setRepetitionFrequency(changes.getRepetitionFrequency());
    repetition.setRepetitionEnd(changes.getRepetitionEnd());
    Transaction template = repetition.getTransaction();
    categoryService.resolve(account, changes.getTransaction());
    template.applyFrom(changes.getTransaction());
    template.setCategory(changes.getTransaction().getCategory());
    template.setTags(tagService.resolve(account, changes.getTransaction().getTags()));
    materialize(repetition);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    account.removeRepetition(getByIdAndAccount(id, account));
  }

  public void materializeById(Long id) {
    repetitionRepository.findById(id).ifPresent(this::materialize);
  }

  private void materialize(Repetition repetition) {
    LocalDate lastOccurrence = repetition.getLastOccurrenceDate();
    for (LocalDate date : repetition.getRepeatingDates(LocalDate.now(clock))) {
      if (lastOccurrence != null && !date.isAfter(lastOccurrence)) {
        continue;
      }
      Transaction occurrence = repetition.getTransaction().occurrenceOn(date);
      repetition.getAccount().addTransaction(occurrence);
      transactionRepository.save(occurrence);
      repetition.setLastOccurrenceDate(date);
    }
  }
}
