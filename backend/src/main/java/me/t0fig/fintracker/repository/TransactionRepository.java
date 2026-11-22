package me.t0fig.fintracker.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionRepository
    extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

  Optional<Transaction> findByIdAndAccount(Long id, Account account);

  List<Transaction> findAllByAccount(Account account);

  @Query(
      "select coalesce(sum(t.amount), 0) from Transaction t"
          + " where t.account = :account and t.category = :category")
  BigDecimal sumByAccountAndCategory(
      @Param("account") Account account, @Param("category") Category category);
}
