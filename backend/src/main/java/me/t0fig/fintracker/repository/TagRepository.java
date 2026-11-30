package me.t0fig.fintracker.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TagRepository extends JpaRepository<Tag, Long> {

  Optional<Tag> findByIdAndAccount(Long id, Account account);

  Optional<Tag> findByNameAndAccount(String name, Account account);

  List<Tag> findAllByAccount(Account account);

  List<Tag> findAllByAccountAndNameIn(Account account, Collection<String> names);

  boolean existsByNameAndAccount(String name, Account account);

  @Query(
      "select t.id as id, count(tr.id) as count from Tag t left join t.transactions tr"
          + " where t.account = :account group by t.id")
  List<TagUsage> countTransactions(@Param("account") Account account);
}
