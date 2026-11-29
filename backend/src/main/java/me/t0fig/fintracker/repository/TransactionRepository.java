package me.t0fig.fintracker.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository
    extends JpaRepository<Transaction, Long>,
        JpaSpecificationExecutor<Transaction>,
        TransactionTotals {

  Optional<Transaction> findByIdAndAccount(Long id, Account account);

  List<Transaction> findAllByAccountAndIdIn(Account account, Collection<Long> ids);

  List<Transaction> findAllByAccount(Account account);

  boolean existsByCategory(Category category);

  @Query(
      value =
          """
          select payee, type, category_id as categoryId from (
            select distinct on (lower(payee), type) payee, type, category_id, date, id
            from transactions
            where account_id = :accountId
            order by lower(payee), type, date desc, id desc
          ) latest
          order by date desc, id desc
          limit :limit
          """,
      nativeQuery = true)
  List<LatestPayee> findLatestPayees(@Param("accountId") Long accountId, @Param("limit") int limit);
}
