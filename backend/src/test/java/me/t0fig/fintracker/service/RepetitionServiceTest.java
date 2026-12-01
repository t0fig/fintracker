package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class RepetitionServiceTest {

  private static final LocalDate TODAY = LocalDate.now();

  @Mock private RepetitionRepository repetitionRepository;
  @Mock private TransactionRepository transactionRepository;
  @Mock private TagService tagService;
  @Mock private CategoryService categoryService;

  private RepetitionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new RepetitionService(
            repetitionRepository,
            transactionRepository,
            tagService,
            categoryService,
            Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));
    account = new Account("main");
    lenient()
        .when(transactionRepository.save(any(Transaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
  }

  private Repetition scheduled(LocalDate startDate, RepetitionEnd end) {
    Repetition repetition = new Repetition(startDate, new RepetitionFrequencyDays(1), end);
    repetition.setTransaction(
        Transaction.builder()
            .payee("rent")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(100))
            .date(startDate)
            .build());
    repetition.setId(1L);
    account.addRepetition(repetition);
    lenient().when(repetitionRepository.findById(1L)).thenReturn(Optional.of(repetition));
    return repetition;
  }

  @Test
  void everyPastOccurrenceIsMaterialized() {
    scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .containsExactlyInAnyOrder(
            TODAY.minusDays(3), TODAY.minusDays(2), TODAY.minusDays(1), TODAY);
  }

  @Test
  void generationResumesFromTheLastOccurrence() {
    Repetition repetition = scheduled(TODAY.minusDays(10), new RepetitionEndNever());
    repetition.setLastOccurrenceDate(TODAY.minusDays(2));

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .containsExactlyInAnyOrder(TODAY.minusDays(1), TODAY);
  }

  @Test
  void theLastOccurrenceDateIsAdvanced() {
    Repetition repetition = scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(repetition.getLastOccurrenceDate()).isEqualTo(TODAY);
  }

  @Test
  void materializedOccurrencesCopyTheTemplateButNotItsId() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    repetition.getTransaction().setId(42L);

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .isNotEmpty()
        .allSatisfy(t -> {
          assertThat(t.getId()).isNull();
          assertThat(t.getPayee()).isEqualTo("rent");
          assertThat(t.getAmount()).isEqualTo(Money.money(100));
        });
  }

  @Test
  void materializedOccurrencesCarryTheTemplateTags() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    repetition.getTransaction().getTags().add(new Tag("housing"));

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .isNotEmpty()
        .allSatisfy(t ->
            assertThat(t.getTags().stream().map(Tag::getName).toList())
                .isEqualTo(List.of("housing")));
  }

  @Test
  void nothingHappensForAnUnknownRepetition() {
    service.materializeById(99L);

    verify(transactionRepository, never()).save(any(Transaction.class));
  }

  @Test
  void generationStopsAtTheConfiguredEndDate() {
    scheduled(TODAY.minusDays(10), new RepetitionEndDate(TODAY.minusDays(8)));

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .containsExactly(TODAY.minusDays(10), TODAY.minusDays(9), TODAY.minusDays(8));
  }

  @Test
  void anOccurrenceFallingTodayIsMaterialized() {
    scheduled(TODAY, new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(account.getTransactions()).extracting(Transaction::getDate).containsExactly(TODAY);
  }

  @Test
  void aFutureStartMaterializesNothingYet() {
    scheduled(TODAY.plusDays(3), new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(account.getTransactions()).isEmpty();
  }

  @Test
  void aCountStopsMaterializationAfterThatManyOccurrences() {
    scheduled(TODAY.minusDays(10), new RepetitionEndAfterXTimes(3));

    service.materializeById(1L);

    assertThat(account.getTransactions()).hasSize(3);
  }

  @Test
  void aSecondRunAddsNothingNew() {
    scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.materializeById(1L);
    int afterFirstRun = account.getTransactions().size();
    service.materializeById(1L);

    assertThat(account.getTransactions()).hasSize(afterFirstRun);
  }

  @Test
  void anOccurrenceAlreadyRecordedIsNotAddedAgain() {
    Repetition repetition = scheduled(TODAY.minusDays(2), new RepetitionEndNever());
    Transaction recorded =
        Transaction.builder()
            .payee(" Rent ")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(100))
            .date(TODAY.minusDays(1))
            .build();
    when(transactionRepository.findAll(ArgumentMatchers.<Specification<Transaction>>any()))
        .thenReturn(List.of(recorded));

    service.materializeById(1L);

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .containsExactlyInAnyOrder(TODAY.minusDays(2), TODAY);
    assertThat(repetition.getLastOccurrenceDate()).isEqualTo(TODAY);
  }

  @Test
  void listingIncludesEndedRepetitionsFlaggedAsEnded() {
    Repetition ended =
        new Repetition(
            TODAY.minusDays(30),
            new RepetitionFrequencyDays(1),
            new RepetitionEndDate(TODAY.minusDays(20)));
    when(repetitionRepository.findAllByAccount(account)).thenReturn(List.of(ended));

    assertThat(service.getRepetitions(account)).containsExactly(ended);
    assertThat(ended.hasEndedBefore(TODAY)).isTrue();
  }

  @Test
  void updatingAnUnknownRepetitionIsReportedAsNotFound() {
    when(repetitionRepository.findByIdAndAccount(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() ->
            service.updateByIdAndAccount(99L, account, scheduled(TODAY, new RepetitionEndNever())))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void deletingAnUnknownRepetitionIsReportedAsNotFound() {
    when(repetitionRepository.findByIdAndAccount(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteByIdAndAccount(99L, account))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void deletingARepetitionRemovesItFromTheAccount() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    when(repetitionRepository.findByIdAndAccount(1L, account)).thenReturn(Optional.of(repetition));

    service.deleteByIdAndAccount(1L, account);

    assertThat(account.getRepetitions()).doesNotContain(repetition);
  }
}
