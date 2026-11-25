package me.t0fig.fintracker.service;

import java.util.List;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TagService {

  private final TagRepository tagRepository;

  private final TransactionRepository transactionRepository;

  private final AccountRepository accountRepository;

  @Autowired
  public TagService(
      TagRepository tagRepository,
      TransactionRepository transactionRepository,
      AccountRepository accountRepository) {
    this.tagRepository = tagRepository;
    this.transactionRepository = transactionRepository;
    this.accountRepository = accountRepository;
  }

  @Transactional(readOnly = true)
  public List<Tag> getAllByAccount(Account account) {
    return tagRepository.findAllByAccount(account);
  }

  @Transactional(readOnly = true)
  public Tag getByIdAndAccount(Long id, Account account) {
    return tagRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(() -> new NotFoundException(String.format("Tag with id %d not found!", id)));
  }

  public Long add(String name, Account account) {
    if (tagRepository.existsByNameAndAccount(name, account)) {
      throw new IllegalArgumentException(String.format("Tag with name %s already exists!", name));
    }
    Tag tag = tagRepository.save(new Tag(name));
    account.addTag(tag);
    accountRepository.save(account);
    return tag.getId();
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    Tag tag =
        tagRepository
            .findByIdAndAccount(id, account)
            .orElseThrow(
                () -> new NotFoundException(String.format("Tag with id %d not found!", id)));
    List<Transaction> transactions = List.copyOf(tag.getTransactions());
    for (Transaction transaction : transactions) {
      transaction.removeTag(tag);
      transactionRepository.save(transaction);
    }
    account.removeTag(tag);
    accountRepository.save(account);
  }
}
