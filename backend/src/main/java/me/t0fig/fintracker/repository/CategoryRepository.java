package me.t0fig.fintracker.repository;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

  Optional<Category> findByIdAndAccount(Long id, Account account);

  List<Category> findAllByAccountOrderByPositionAscIdAsc(Account account);

  boolean existsByNameAndAccount(String name, Account account);

  @Query("select coalesce(max(c.position) + 1, 0) from Category c where c.account = :account")
  int nextPosition(Account account);
}
