package me.t0fig.fintracker.service;

import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class UserProvisioner {

  private final UserRepository userRepository;

  UserProvisioner(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void create(String username, String keycloakId) {
    userRepository.saveAndFlush(new User(username, keycloakId));
  }
}
