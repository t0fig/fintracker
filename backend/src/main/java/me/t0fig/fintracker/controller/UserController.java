package me.t0fig.fintracker.controller;

import me.t0fig.fintracker.model.dto.AccountDTO;
import me.t0fig.fintracker.model.dto.UserDTO;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/user")
public class UserController {

  UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<UserDTO> get(Authentication auth) {
    return ResponseEntity.ok(userService.getUser(auth).toDTO());
  }

  @GetMapping("/current-account")
  public ResponseEntity<AccountDTO> getCurrentAccount(Authentication auth) {
    return ResponseEntity.ok(userService.getCurrentAccountOfUser(auth).toDTO());
  }

  @PutMapping("/current-account")
  public ResponseEntity<Void> updateCurrentAccount(
      Authentication auth, @RequestBody AccountDTO accountDTO) {
    userService.setCurrentAccountOfUser(accountDTO.id(), userService.getUser(auth));
    return ResponseEntity.ok().build();
  }

  @DeleteMapping
  public ResponseEntity<Void> delete(Authentication auth) {
    userService.deleteUserData(userService.getUser(auth).getUsername());
    return ResponseEntity.ok().build();
  }
}
