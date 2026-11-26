package me.t0fig.fintracker.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TagRepository extends JpaRepository<Tag, Long> {

  Optional<Tag> findByIdAndAccount(Long id, Account account);

  Optional<Tag> findByNameAndAccount(String name, Account account);

  List<Tag> findAllByAccount(Account account);

  List<Tag> findAllByAccountAndNameIn(Account account, Collection<String> names);

  boolean existsByNameAndAccount(String name, Account account);
}
