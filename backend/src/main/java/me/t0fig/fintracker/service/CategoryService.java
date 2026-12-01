package me.t0fig.fintracker.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.CategoryQueries;
import me.t0fig.fintracker.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CategoryService {

  private final CategoryQueries categoryQueries;
  private final CategoryRepository categoryRepository;

  public CategoryService(CategoryQueries categoryQueries, CategoryRepository categoryRepository) {
    this.categoryQueries = categoryQueries;
    this.categoryRepository = categoryRepository;
  }

  @Transactional(readOnly = true)
  public List<Category> getAllByAccount(Account account) {
    return categoryQueries.all(account);
  }

  @Transactional(readOnly = true)
  public Category getByIdAndAccount(Long id, Account account) {
    return categoryQueries
        .byId(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Category with id %d not found!", id)));
  }

  public Long add(Account account, Category category) {
    rejectDuplicateName(category.getName(), account);
    return categoryQueries.insert(account, category);
  }

  public void updateByIdAndAccount(Long id, Account account, Category changes) {
    Category category = getByIdAndAccount(id, account);
    if (!category.getName().equals(changes.getName())) {
      rejectDuplicateName(changes.getName(), account);
    }
    if (category.getKind() != changes.getKind() && categoryQueries.inUse(id)) {
      throw new InvalidInputException(
          String.format(
              "Category %s has transactions, so its kind cannot change!", category.getName()));
    }
    category.applyFrom(changes);
    categoryQueries.update(category);
  }

  public void reorder(Account account, List<Long> ids) {
    List<Long> owned = categoryQueries.all(account).stream().map(Category::getId).toList();
    if (ids.size() != owned.size() || !new HashSet<>(ids).equals(new HashSet<>(owned))) {
      throw new InvalidInputException("The order must list every category of the account once!");
    }
    categoryQueries.reorder(ids);
  }

  public void deleteByIdAndAccount(Long id, Account account) {
    categoryQueries.delete(getByIdAndAccount(id, account).getId());
  }

  public void resolve(Account account, Transaction transaction) {
    resolveAll(account, List.of(transaction));
  }

  public void resolveAll(Account account, List<Transaction> transactions) {
    if (transactions.stream().allMatch(transaction -> transaction.getCategory() == null)) {
      return;
    }
    List<Category> existing = categoryRepository.findAllByAccountOrderByPositionAscIdAsc(account);
    Map<Long, Category> byId =
        existing.stream().collect(Collectors.toMap(Category::getId, Function.identity()));
    Map<String, Category> byName =
        existing.stream().collect(Collectors.toMap(Category::getName, Function.identity()));
    for (Transaction transaction : transactions) {
      Category requested = transaction.getCategory();
      if (requested == null) {
        continue;
      }
      Category category =
          requested.getId() != null
              ? byId.get(requested.getId())
              : byName.computeIfAbsent(
                  requested.getName(), name -> created(account, name, transaction.getType()));
      if (category == null) {
        throw new InvalidInputException(
            String.format("Category with id %d not found!", requested.getId()));
      }
      requireFits(category, transaction);
      transaction.setCategory(category);
    }
  }

  public void categoriseAll(Account account, List<Transaction> transactions, Long categoryId) {
    Category category =
        categoryId == null
            ? null
            : categoryRepository
                .findByIdAndAccount(categoryId, account)
                .orElseThrow(() ->
                    new InvalidInputException(
                        String.format("Category with id %d not found!", categoryId)));
    if (category != null) {
      transactions.forEach(transaction -> requireFits(category, transaction));
    }
    transactions.forEach(transaction -> transaction.setCategory(category));
  }

  private static void requireFits(Category category, Transaction transaction) {
    if (!category.getKind().accepts(transaction.getType())) {
      throw new InvalidInputException(
          String.format(
              "Category %s is for %s transactions!",
              category.getName(), category.getKind().wire()));
    }
  }

  private Category created(Account account, String name, TransactionType kind) {
    Category category = Category.imported(name, kind);
    category.setPosition(categoryRepository.nextPosition(account));
    account.addCategory(category);
    return categoryRepository.save(category);
  }

  private void rejectDuplicateName(String name, Account account) {
    if (categoryQueries.nameTaken(name, account)) {
      throw new InvalidInputException(String.format("Category with name %s already exists!", name));
    }
  }
}
