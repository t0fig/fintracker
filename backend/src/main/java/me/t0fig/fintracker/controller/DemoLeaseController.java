package me.t0fig.fintracker.controller;

import java.net.URI;
import me.t0fig.fintracker.model.DemoLease;
import me.t0fig.fintracker.model.dto.DemoLeaseDTO;
import me.t0fig.fintracker.service.DemoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/demo/leases")
public class DemoLeaseController {

  private final DemoService demoService;

  public DemoLeaseController(DemoService demoService) {
    this.demoService = demoService;
  }

  @PostMapping
  public ResponseEntity<DemoLeaseDTO> claim() {
    DemoLease lease = demoService.claim();
    return ResponseEntity.created(URI.create("/api/v1/demo/leases/" + lease.username()))
        .body(new DemoLeaseDTO(lease.username(), lease.expiresAt()));
  }

  @DeleteMapping("/{username}")
  public ResponseEntity<Void> release(@PathVariable String username) {
    demoService.release(username);
    return ResponseEntity.noContent().build();
  }
}
