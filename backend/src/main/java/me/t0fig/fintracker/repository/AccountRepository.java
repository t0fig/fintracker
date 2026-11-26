package me.t0fig.fintracker.repository;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

  List<Account> findAllByOwner(User owner);

  Optional<Account> findByIdAndOwner(Long id, User owner);

  boolean existsByNameAndOwner(String name, User owner);
}
