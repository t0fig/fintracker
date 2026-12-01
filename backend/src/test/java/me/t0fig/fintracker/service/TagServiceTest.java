package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.repository.TagQueries;
import me.t0fig.fintracker.repository.TagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

  @Mock private TagQueries tagQueries;
  @Mock private TagRepository tagRepository;

  private TagService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new TagService(tagQueries, tagRepository);
    account = new Account("main");
  }

  @Test
  void resolvingReusesKnownTagsAndCreatesUnknownOnesInOrder() {
    Tag food = new Tag("food");
    food.setId(5L);
    when(tagRepository.findAllByAccountAndNameIn(eq(account), any())).thenReturn(List.of(food));
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));

    var resolved =
        service.resolve(account, List.of(new Tag("weekly"), new Tag("food"), new Tag(" ")));

    assertThat(resolved).extracting(Tag::getName).containsExactly("weekly", "food");
    assertThat(resolved).contains(food);
    assertThat(account.getTags()).extracting(Tag::getName).containsExactly("weekly");
    verify(tagRepository).findAllByAccountAndNameIn(eq(account), any());
  }

  @Test
  void resolvingNoNamesQueriesNothing() {
    assertThat(service.resolve(account, List.of())).isEmpty();
    verify(tagRepository, never()).findAllByAccountAndNameIn(any(), any());
  }
}
