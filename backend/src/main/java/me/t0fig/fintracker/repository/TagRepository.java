package me.t0fig.fintracker.repository;

import java.util.Collection;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {

  List<Tag> findAllByAccountAndNameIn(Account account, Collection<String> names);
}
