package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.service.RepetitionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/accounts/{accountId}/repetitions")
public class RepetitionController {

  private final RepetitionService repetitionService;
  private final Clock clock;

  public RepetitionController(RepetitionService repetitionService, Clock clock) {
    this.clock = clock;
    this.repetitionService = repetitionService;
  }

  @GetMapping
  public ResponseEntity<List<RepetitionDTO>> getAll(Account account) {
    LocalDate today = account.today(clock);
    return ResponseEntity.ok(
        repetitionService.getRepetitions(account).stream()
            .map(repetition -> repetition.toDTO(today))
            .toList());
  }

  @GetMapping("/{id}")
  public ResponseEntity<RepetitionDTO> get(Account account, @PathVariable Long id) {
    return ResponseEntity.ok(
        repetitionService.getByIdAndAccount(id, account).toDTO(account.today(clock)));
  }

  @ResponseStatus(HttpStatus.CREATED)
  @PostMapping
  public ResponseEntity<Long> add(
      Account account, @Valid @RequestBody RepetitionDTO repetitionDTO) {
    Long id = repetitionService.add(account, repetitionDTO.toRepetition(account.today(clock)));
    return ResponseEntity.created(
            URI.create("/api/v1/accounts/" + account.getId() + "/repetitions/" + id))
        .body(id);
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Account account, @PathVariable Long id, @Valid @RequestBody RepetitionDTO repetitionDTO) {
    repetitionService.updateByIdAndAccount(
        id, account, repetitionDTO.toRepetition(account.today(clock)));
    return ResponseEntity.noContent().build();
  }

  @ResponseStatus(HttpStatus.NO_CONTENT)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Account account, @PathVariable Long id) {
    repetitionService.deleteByIdAndAccount(id, account);
    return ResponseEntity.noContent().build();
  }
}
