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
  public List<Repetition> getRepetitions(Account account) {
    return repetitionRepository.findAllByAccount(account).stream().toList();
  }

  @Transactional(readOnly = true)
  public Repetition getByIdAndAccount(Long id, Account account) {
    return repetitionRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Repetition with id %d not found!", id)));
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
    materialize(repetition);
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
    repetition.setLastOccurrenceDate(originalrepetition.getLastOccurrenceDate());
    Transaction originalTransaction = originalrepetition.getTransaction();
    Transaction transaction = repetition.getTransaction();
    transaction.setId(originalTransaction.getId());
    List<Tag> tags = List.copyOf(transaction.getTags());
    transaction.removeTags(originalTransaction.getTags());
    transaction.setTags(new LinkedHashSet<>());
    addTagsToTransaction(account, tags, transaction);
    accountRepository.save(account);
    materialize(repetitionRepository.save(repetition));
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
    for (Repetition repetition : repetitionRepository.findAll()) {
      materialize(repetition);
    }
  }

  private void materialize(Repetition repetition) {
    LocalDate now = LocalDate.now();
    LocalDate lastOccurrence = repetition.getLastOccurrenceDate();
    Account account = repetition.getAccount();
    boolean added = false;
    for (LocalDate date : repetition.getRepeatingDates(now)) {
      if (date.isAfter(now) || (lastOccurrence != null && !date.isAfter(lastOccurrence))) {
        continue;
      }
      Transaction transaction = new Transaction(repetition.getTransaction());
      transaction.setId(null);
      transaction.setDate(date);
      Set<Tag> tags = transaction.getTags();
      transaction.setTags(new LinkedHashSet<>());
      transaction = transactionRepository.save(transaction);
      for (Tag tag : tags) {
        transaction.addTag(tag);
      }
      account.addTransaction(transaction);
      repetition.setLastOccurrenceDate(date);
      added = true;
    }
    if (added) {
      accountRepository.save(account);
      repetitionRepository.save(repetition);
    }
  }
}
