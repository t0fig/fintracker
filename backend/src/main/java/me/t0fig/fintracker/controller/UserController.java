package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import me.t0fig.fintracker.model.dto.AccountDTO;
import me.t0fig.fintracker.model.dto.CurrentAccountDTO;
import me.t0fig.fintracker.model.dto.TimeZoneDTO;
import me.t0fig.fintracker.model.dto.UserDTO;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/user")
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<UserDTO> get(JwtAuthenticationToken auth) {
    return ResponseEntity.ok(userService.getUser(auth).toDTO(auth.getToken().getExpiresAt()));
  }

  @GetMapping("/current-account")
  public ResponseEntity<AccountDTO> getCurrentAccount(Authentication auth) {
    return ResponseEntity.ok(userService.getCurrentAccountOfUser(auth).toDTO());
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/current-account")
  public ResponseEntity<Void> updateCurrentAccount(
      Authentication auth, @Valid @RequestBody CurrentAccountDTO currentAccount) {
    userService.setCurrentAccountOfUser(currentAccount.id(), userService.getUser(auth));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/time-zone")
  public ResponseEntity<Void> updateTimeZone(
      Authentication auth, @Valid @RequestBody TimeZoneDTO timeZone) {
    userService.setTimeZone(userService.getUser(auth), timeZone.timeZone());
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping
  public ResponseEntity<Void> delete(Authentication auth) {
    userService.deleteUser(userService.getUser(auth));
    return ResponseEntity.noContent().build();
  }
}
