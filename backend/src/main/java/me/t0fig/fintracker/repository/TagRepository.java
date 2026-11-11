package me.t0fig.fintracker.repository;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TagRepository extends JpaRepository<Tag, Integer> {

  Optional<Tag> findByIdAndAccount(Long id, Account account);

  Optional<Tag> findByNameAndAccount(String name, Account account);

  List<Tag> findAllByAccount(Account account);

  boolean existsByNameAndAccount(String name, Account account);
}
