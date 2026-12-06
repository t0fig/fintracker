package me.t0fig.fintracker.controller;

import jakarta.validation.Valid;
import me.t0fig.fintracker.model.dto.TimeZoneDTO;
import me.t0fig.fintracker.service.DemoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo/session")
public class DemoSessionController {

  private final DemoService demoService;

  public DemoSessionController(DemoService demoService) {
    this.demoService = demoService;
  }

  @PutMapping
  public ResponseEntity<Void> start(
      JwtAuthenticationToken auth, @Valid @RequestBody TimeZoneDTO timeZone) {
    demoService.start(auth, timeZone.timeZone());
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping
  public ResponseEntity<Void> end(JwtAuthenticationToken auth) {
    demoService.end(auth);
    return ResponseEntity.noContent().build();
  }
}
