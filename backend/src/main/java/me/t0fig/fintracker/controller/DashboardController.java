package me.t0fig.fintracker.controller;

import java.time.LocalDate;
import me.t0fig.fintracker.model.dto.DashboardDTO;
import me.t0fig.fintracker.service.DashboardService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {

  private final UserService userService;
  private final DashboardService dashboardService;

  public DashboardController(UserService userService, DashboardService dashboardService) {
    this.userService = userService;
    this.dashboardService = dashboardService;
  }

  @GetMapping
  public ResponseEntity<DashboardDTO> get(
      Authentication auth,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
      @RequestParam(name = "compare_start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate compareStart,
      @RequestParam(name = "compare_end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate compareEnd,
      @RequestParam(defaultValue = "6") int months) {
    return ResponseEntity.ok(
        dashboardService
            .dashboard(
                userService.getCurrentAccountOfUser(auth),
                start,
                end,
                compareStart,
                compareEnd,
                months)
            .toDTO());
  }
}
