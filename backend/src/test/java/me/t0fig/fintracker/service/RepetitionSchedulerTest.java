package me.t0fig.fintracker.service;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import me.t0fig.fintracker.repository.RepetitionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RepetitionSchedulerTest {

  @Mock private RepetitionRepository repetitionRepository;
  @Mock private RepetitionService repetitionService;

  @Test
  void oneFailingRepetitionDoesNotStopTheOthers() {
    when(repetitionRepository.findAllIds()).thenReturn(List.of(1L, 2L, 3L));
    lenient()
        .doThrow(new IllegalStateException("broken row"))
        .when(repetitionService)
        .materializeById(2L);

    new RepetitionScheduler(repetitionRepository, repetitionService).materializeAll();

    verify(repetitionService).materializeById(1L);
    verify(repetitionService).materializeById(3L);
  }
}
