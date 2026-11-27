package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.AccountDTO;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

  private final AccountService accountService;
  private final UserService userService;

  public AccountController(AccountService accountService, UserService userService) {
    this.accountService = accountService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<AccountDTO>> getAll(Authentication auth) {
    return ResponseEntity.ok(
        accountService.getAllByOwner(userService.getUser(auth)).stream()
            .map(Account::toDTO)
            .toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<AccountDTO> get(Authentication auth, @PathVariable Long id) {
    return ResponseEntity.ok(accountService.getByIdAndOwner(id, userService.getUser(auth)).toDTO());
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(Authentication auth, @Valid @RequestBody AccountDTO accountDTO) {
    Long id =
        accountService.add(accountDTO.name(), accountDTO.currency(), userService.getUser(auth));
    return ResponseEntity.created(URI.create("/api/v1/accounts/" + id)).body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Authentication auth, @PathVariable Long id, @Valid @RequestBody AccountDTO accountDTO) {
    accountService.updateByIdAndOwner(
        id, accountDTO.name(), accountDTO.currency(), userService.getUser(auth));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    accountService.deleteByIdAndOwner(id, userService.getUser(auth));
    return ResponseEntity.noContent().build();
  }
}
