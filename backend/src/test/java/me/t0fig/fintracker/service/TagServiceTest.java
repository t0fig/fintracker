package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.TagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

  @Mock private TagRepository tagRepository;

  private TagService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new TagService(tagRepository);
    account = new Account("main");
  }

  @Test
  void aDuplicateNameIsRejected() {
    when(tagRepository.existsByNameAndAccount("food", account)).thenReturn(true);

    assertThatThrownBy(() -> service.add("food", account))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("already exists");
    verify(tagRepository, never()).save(any());
  }

  @Test
  void aNewTagIsAttachedToTheAccount() {
    when(tagRepository.save(any(Tag.class)))
        .thenAnswer(
            invocation -> {
              Tag tag = invocation.getArgument(0);
              tag.setId(4L);
              return tag;
            });

    assertThat(service.add("food", account)).isEqualTo(4L);
    assertThat(account.getTags()).extracting(Tag::getName).containsExactly("food");
  }

  @Test
  void deletingATagDetachesItFromItsTransactions() {
    Tag tag = new Tag("food");
    tag.setId(4L);
    account.addTag(tag);
    Transaction transaction =
        Transaction.builder()
            .name("coffee")
            .category(Category.EXPENSE)
            .amount(me.t0fig.fintracker.Money.money(4.5))
            .date(LocalDate.of(2026, 3, 9))
            .build();
    transaction.setId(1L);
    transaction.getTags().add(tag);
    tag.getTransactions().add(transaction);
    when(tagRepository.findByIdAndAccount(4L, account)).thenReturn(Optional.of(tag));

    service.deleteByIdAndAccount(4L, account);

    assertThat(transaction.getTags()).isEmpty();
    assertThat(account.getTags()).isEmpty();
  }

  @Test
  void resolvingReusesKnownTagsAndCreatesUnknownOnesInOrder() {
    Tag food = new Tag("food");
    food.setId(5L);
    when(tagRepository.findAllByAccountAndNameIn(eq(account), any()))
        .thenReturn(java.util.List.of(food));
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));

    var resolved =
        service.resolve(
            account, java.util.List.of(new Tag("weekly"), new Tag("food"), new Tag(" ")));

    assertThat(resolved).extracting(Tag::getName).containsExactly("weekly", "food");
    assertThat(resolved).contains(food);
    assertThat(account.getTags()).extracting(Tag::getName).containsExactly("weekly");
    verify(tagRepository).findAllByAccountAndNameIn(eq(account), any());
  }

  @Test
  void resolvingNoNamesQueriesNothing() {
    assertThat(service.resolve(account, java.util.List.of())).isEmpty();
    verify(tagRepository, never()).findAllByAccountAndNameIn(any(), any());
  }
}
