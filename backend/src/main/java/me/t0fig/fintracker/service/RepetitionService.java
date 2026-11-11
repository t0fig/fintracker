package me.t0fig.fintracker.service;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RepetitionService {

  private final RepetitionRepository repetitionRepository;
  private final AccountRepository accountRepository;
  private final TransactionRepository transactionRepository;
  private final TagRepository tagRepository;

  public RepetitionService(
      RepetitionRepository repetitionRepository,
      AccountRepository accountRepository,
      TransactionRepository transactionRepository,
      TagRepository tagRepository) {
    this.repetitionRepository = repetitionRepository;
    this.accountRepository = accountRepository;
    this.transactionRepository = transactionRepository;
    this.tagRepository = tagRepository;
  }

  @Transactional(readOnly = true)
  public List<Repetition> getActiveRepetitions(Account account) {
    return repetitionRepository.findAllByAccount(account).stream().toList();
  }

  public Long add(Account account, Repetition repetition) {
    Transaction transaction = repetition.getTransaction();
    repetition.setTransaction(null);
    repetition = repetitionRepository.save(repetition);
    List<Tag> tags = List.copyOf(transaction.getTags());
    transaction.setTags(new LinkedHashSet<>());
    transaction = transactionRepository.save(transaction);
    addTagsToTransaction(account, tags, transaction);
    repetition.setTransaction(transaction);
    account.addRepetition(repetition);
    accountRepository.save(account);
    repeatTransactions();
    return repetition.getId();
  }

  public void updateByIdAndAccount(Long id, Account account, Repetition repetition) {
    Repetition originalrepetition =
        repetitionRepository
            .findByIdAndAccount(id, account)
            .orElseThrow(
                () -> new NotFoundException(String.format("Repetition with id %d not found!", id)));
    repetition.setId(id);
    repetition.setAccount(account);
    Transaction originalTransaction = originalrepetition.getTransaction();
    Transaction transaction = repetition.getTransaction();
    transaction.setId(originalTransaction.getId());
    List<Tag> tags = List.copyOf(transaction.getTags());
    transaction.removeTags(Set.copyOf(originalTransaction.getTags()));
    transaction.setTags(new LinkedHashSet<>());
    addTagsToTransaction(account, tags, transaction);
    accountRepository.save(account);
    repetitionRepository.save(repetition);
    repeatTransactions();
  }

  private void addTagsToTransaction(Account account, List<Tag> tags, Transaction transaction) {
    for (Tag tag : tags) {
      Optional<Tag> tagOpt = tagRepository.findByNameAndAccount(tag.getName(), account);
      if (tagOpt.isPresent()) {
        transaction.addTag(tagOpt.get());
      } else {
        tag = tagRepository.save(tag);
        account.addTag(tag);
        transaction.addTag(tag);
      }
    }
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    Repetition repetition =
        repetitionRepository
            .findByIdAndAccount(id, account)
            .orElseThrow(
                () -> new NotFoundException(String.format("Repetition with id %d not found!", id)));
    Transaction transaction = repetition.getTransaction();
    List<Tag> tags = List.copyOf(transaction.getTags());
    for (Tag tag : tags) {
      transaction.removeTag(tag);
    }
    transactionRepository.save(transaction);
    account.removeRepetition(repetition);
    accountRepository.save(account);
  }

  @Scheduled(fixedRate = 4 * 60 * 60 * 1000)
  public void repeatTransactions() {
    LocalDate now = LocalDate.now();
    List<Repetition> repetitions = repetitionRepository.findAll();
    if (repetitions.isEmpty()) {
      return;
    }
    for (Repetition repetition : repetitions) {
      LocalDate lastOccurrence = repetition.getLastOccurrenceDate();
      LocalDate nextDate;
      if (lastOccurrence == null) {
        nextDate = repetition.getStartDate();
      } else {
        nextDate = repetition.getRepetitionFrequency().getNextDate(lastOccurrence);
      }
      while (nextDate.isBefore(now)) {
        Transaction transaction = new Transaction(repetition.getTransaction());
        Account account = repetition.getAccount();
        transaction.setId(null);
        transaction.setDate(nextDate);
        Set<Tag> tags = transaction.getTags();
        transaction.setTags(new LinkedHashSet<>());
        transaction = transactionRepository.save(transaction);
        for (Tag tag : tags) {
          transaction.addTag(tag);
        }
        account.addTransaction(transaction);
        accountRepository.save(account);
        repetition.setLastOccurrenceDate(nextDate);
        repetitionRepository.save(repetition);
        nextDate = repetition.getRepetitionFrequency().getNextDate(nextDate);
      }
    }
  }
}
