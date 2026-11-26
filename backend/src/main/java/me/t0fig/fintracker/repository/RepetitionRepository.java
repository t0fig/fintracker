package me.t0fig.fintracker.repository;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface RepetitionRepository extends JpaRepository<Repetition, Long> {

  List<Repetition> findAllByAccount(Account account);

  @Query("select r.id from Repetition r")
  List<Long> findAllIds();

  Optional<Repetition> findByIdAndAccount(Long id, Account account);
}
