package me.t0fig.fintracker.repository;

import java.util.Optional;
import me.t0fig.fintracker.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByKeycloakId(String keyCloakId);
}
