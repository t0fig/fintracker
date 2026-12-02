package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.service.RepetitionService;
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
@RequestMapping("/api/v1/repetitions")
public class RepetitionController {

  private final RepetitionService repetitionService;
  private final UserService userService;
  private final Clock clock;

  public RepetitionController(
      RepetitionService repetitionService, UserService userService, Clock clock) {
    this.clock = clock;
    this.repetitionService = repetitionService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<RepetitionDTO>> getAll(Authentication auth) {
    Account account = userService.getCurrentAccountOfUser(auth);
    LocalDate today = account.today(clock);
    return ResponseEntity.ok(
        repetitionService.getRepetitions(account).stream()
            .map(repetition -> repetition.toDTO(today))
            .toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<RepetitionDTO> get(Authentication auth, @PathVariable Long id) {
    Account account = userService.getCurrentAccountOfUser(auth);
    return ResponseEntity.ok(
        repetitionService.getByIdAndAccount(id, account).toDTO(account.today(clock)));
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(
      Authentication auth, @Valid @RequestBody RepetitionDTO repetitionDTO) {
    Account account = userService.getCurrentAccountOfUser(auth);
    Long id = repetitionService.add(account, repetitionDTO.toRepetition(account.today(clock)));
    return ResponseEntity.created(URI.create("/api/v1/repetitions/" + id)).body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Authentication auth, @PathVariable Long id, @Valid @RequestBody RepetitionDTO repetitionDTO) {
    Account account = userService.getCurrentAccountOfUser(auth);
    repetitionService.updateByIdAndAccount(
        id, account, repetitionDTO.toRepetition(account.today(clock)));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    repetitionService.deleteByIdAndAccount(id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.noContent().build();
  }
}
