package me.t0fig.fintracker.repository;

import java.util.Optional;
import me.t0fig.fintracker.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByKeycloakId(String keyCloakId);

  void deleteByUsername(String username);
}
