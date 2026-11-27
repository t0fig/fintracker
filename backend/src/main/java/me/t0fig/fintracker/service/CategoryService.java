package me.t0fig.fintracker.service;

import java.util.List;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.CategoryRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CategoryService {

  private final CategoryRepository categoryRepository;
  private final TransactionRepository transactionRepository;

  public CategoryService(
      CategoryRepository categoryRepository, TransactionRepository transactionRepository) {
    this.categoryRepository = categoryRepository;
    this.transactionRepository = transactionRepository;
  }

  @Transactional(readOnly = true)
  public List<Category> getAllByAccount(Account account) {
    return categoryRepository.findAllByAccountOrderByPositionAscIdAsc(account);
  }

  @Transactional(readOnly = true)
  public Category getByIdAndAccount(Long id, Account account) {
    return categoryRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Category with id %d not found!", id)));
  }

  public Long add(Account account, Category category) {
    rejectDuplicateName(category.getName(), account);
    if (category.getPosition() == null) {
      category.setPosition(categoryRepository.nextPosition(account));
    }
    account.addCategory(category);
    return categoryRepository.save(category).getId();
  }

  public void updateByIdAndAccount(Long id, Account account, Category changes) {
    Category category = getByIdAndAccount(id, account);
    if (!category.getName().equals(changes.getName())) {
      rejectDuplicateName(changes.getName(), account);
    }
    if (category.getKind() != changes.getKind()
        && transactionRepository.existsByCategory(category)) {
      throw new InvalidInputException(
          String.format(
              "Category %s has transactions, so its kind cannot change!", category.getName()));
    }
    category.applyFrom(changes);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    account.removeCategory(getByIdAndAccount(id, account));
  }

  public void resolve(Account account, Transaction transaction) {
    Category requested = transaction.getCategory();
    if (requested == null) {
      return;
    }
    Category category =
        categoryRepository
            .findByIdAndAccount(requested.getId(), account)
            .orElseThrow(() ->
                new InvalidInputException(
                    String.format("Category with id %d not found!", requested.getId())));
    if (category.getKind() != transaction.getType()) {
      throw new InvalidInputException(
          String.format(
              "Category %s is for %s transactions!",
              category.getName(), category.getKind().wire()));
    }
    transaction.setCategory(category);
  }

  private void rejectDuplicateName(String name, Account account) {
    if (categoryRepository.existsByNameAndAccount(name, account)) {
      throw new InvalidInputException(String.format("Category with name %s already exists!", name));
    }
  }
}
