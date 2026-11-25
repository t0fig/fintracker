package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.util.List;
import me.t0fig.fintracker.model.dto.AccountDTO;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

  AccountService accountService;
  UserService userService;

  public AccountController(AccountService accountService, UserService userService) {
    this.accountService = accountService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<AccountDTO>> getAll(Authentication auth) {
    return ResponseEntity.ok(
        accountService.getAllByOwner(userService.getUser(auth)).stream()
            .map(a -> new AccountDTO(a.getId(), a.getName()))
            .toList());
  }

  @PostMapping
  public ResponseEntity<Long> add(Authentication auth, @Valid @RequestBody AccountDTO accountDTO) {
    return ResponseEntity.ok(accountService.add(accountDTO.name(), userService.getUser(auth)));
  }

  @PutMapping("/{id}")
  public ResponseEntity<Void> rename(
      Authentication auth, @PathVariable Long id, @Valid @RequestBody AccountDTO accountDTO) {
    accountService.renameByIdAndOwner(id, accountDTO.name(), userService.getUser(auth));
    return ResponseEntity.ok().build();
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    accountService.deleteByIdAndOwner(id, userService.getUser(auth));
    return ResponseEntity.ok().build();
  }
}
