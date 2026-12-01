package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.repository.TagQueries;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

  @Mock private TagQueries tagQueries;

  private TagService service;

  @BeforeEach
  void setUp() {
    service = new TagService(tagQueries);
  }

  @Test
  void resolvingSkipsBlankNamesAndDuplicates() {
    when(tagQueries.resolve(7L, Set.of("weekly", "food")))
        .thenReturn(Map.of("weekly", 1L, "food", 2L));

    var resolved =
        service.resolve(
            7L, List.of(new Tag("weekly"), new Tag("food"), new Tag(" "), new Tag("food")));

    assertThat(resolved).containsOnlyKeys("weekly", "food");
  }

  @Test
  void resolvingNoNamesQueriesNothing() {
    assertThat(service.resolve(7L, List.of(new Tag(" ")))).isEmpty();
    verify(tagQueries, never()).resolve(anyLong(), any());
  }
}
