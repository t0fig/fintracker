package me.t0fig.fintracker.service;

import java.util.concurrent.TimeUnit;
import me.t0fig.fintracker.repository.RepetitionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RepetitionScheduler {

  private static final Logger log = LoggerFactory.getLogger(RepetitionScheduler.class);

  private final RepetitionRepository repetitionRepository;
  private final RepetitionService repetitionService;

  public RepetitionScheduler(
      RepetitionRepository repetitionRepository, RepetitionService repetitionService) {
    this.repetitionRepository = repetitionRepository;
    this.repetitionService = repetitionService;
  }

  @Scheduled(fixedRate = 4, timeUnit = TimeUnit.HOURS)
  public void materializeAll() {
    for (Long id : repetitionRepository.findAllIds()) {
      try {
        repetitionService.materializeById(id);
      } catch (RuntimeException e) {
        log.error("Materializing repetition {} failed", id, e);
      }
    }
  }
}
