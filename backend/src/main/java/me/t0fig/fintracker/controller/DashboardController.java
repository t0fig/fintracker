package me.t0fig.fintracker.controller;

import java.time.LocalDate;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.dto.DashboardDTO;
import me.t0fig.fintracker.service.DashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}/dashboard")
public class DashboardController {

  private final DashboardService dashboardService;

  public DashboardController(DashboardService dashboardService) {
    this.dashboardService = dashboardService;
  }

  @GetMapping
  public ResponseEntity<DashboardDTO> get(
      Account account,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(name = "compare_start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate compareStart,
      @RequestParam(name = "compare_end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate compareEnd,
      @RequestParam(defaultValue = "6") int months) {
    return ResponseEntity.ok(
        dashboardService.dashboard(account, start, end, compareStart, compareEnd, months).toDTO());
  }
}
