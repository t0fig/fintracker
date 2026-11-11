package me.t0fig.fintracker.controller;

import java.util.List;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.service.RepetitionService;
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
@RequestMapping("/api/v1/repetitions")
public class RepetitionController {

  RepetitionService repetitionService;
  UserService userService;

  public RepetitionController(RepetitionService repetitionService, UserService userService) {
    this.repetitionService = repetitionService;
    this.userService = userService;
  }

  @GetMapping
  public ResponseEntity<List<RepetitionDTO>> getAll(Authentication auth) {
    return ResponseEntity.ok(
        repetitionService.getActiveRepetitions(userService.getCurrentAccountOfUser(auth)).stream()
            .map(Repetition::toDTO)
            .toList());
  }

  @PostMapping
  public ResponseEntity<Long> add(Authentication auth, @RequestBody RepetitionDTO repetitionDTO) {
    return ResponseEntity.ok(
        repetitionService.add(
            userService.getCurrentAccountOfUser(auth), repetitionDTO.toRepetition()));
  }

  @PostMapping("/refresh")
  public ResponseEntity<Void> refresh() {
    repetitionService.repeatTransactions();
    return ResponseEntity.ok().build();
  }

  @PutMapping("/{id}")
  public ResponseEntity<Void> update(
      Authentication auth, @PathVariable Long id, @RequestBody RepetitionDTO repetitionDTO) {
    repetitionService.updateByIdAndAccount(
        id, userService.getCurrentAccountOfUser(auth), repetitionDTO.toRepetition());
    return ResponseEntity.ok().build();
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(Authentication auth, @PathVariable Long id) {
    repetitionService.deleteByIdAndAccount(id, userService.getCurrentAccountOfUser(auth));
    return ResponseEntity.ok().build();
  }
}
