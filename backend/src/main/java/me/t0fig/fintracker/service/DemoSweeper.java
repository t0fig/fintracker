package me.t0fig.fintracker.service;

import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DemoSweeper {

  private final DemoService demoService;

  public DemoSweeper(DemoService demoService) {
    this.demoService = demoService;
  }

  @Scheduled(fixedRate = 5, timeUnit = TimeUnit.MINUTES)
  public void sweep() {
    demoService.sweep();
  }
}
