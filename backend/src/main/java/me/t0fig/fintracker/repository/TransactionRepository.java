package me.t0fig.fintracker.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TransactionRepository
    extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

  Optional<Transaction> findByIdAndAccount(Long id, Account account);

  List<Transaction> findAllByAccountAndIdIn(Account account, Collection<Long> ids);

  List<Transaction> findAllByAccount(Account account);

  boolean existsByCategory(Category category);
}
