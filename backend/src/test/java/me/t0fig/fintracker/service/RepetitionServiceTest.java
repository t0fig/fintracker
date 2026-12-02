package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.repetition.end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.repository.AccountLocks;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.TransactionWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RepetitionServiceTest {

  private static final LocalDate TODAY = LocalDate.now();
  private static final long ACCOUNT_ID = 4L;

  @Mock private RepetitionQueries repetitionQueries;
  @Mock private TransactionQueries transactionQueries;
  @Mock private TransactionWriter transactionWriter;
  @Mock private TagService tagService;
  @Mock private CategoryService categoryService;
  @Mock private AccountLocks accountLocks;

  private RepetitionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new RepetitionService(
            repetitionQueries,
            transactionQueries,
            transactionWriter,
            tagService,
            categoryService,
            accountLocks,
            Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));
    account = new Account("main");
    account.setId(ACCOUNT_ID);
    lenient().when(transactionQueries.matchKeys(anyLong(), any(), any())).thenReturn(Set.of());
    lenient().when(tagService.resolve(anyLong(), any())).thenReturn(Map.of());
  }

  private Repetition scheduled(LocalDate startDate, RepetitionEnd end) {
    Repetition repetition = new Repetition(startDate, new RepetitionFrequencyDays(1), end);
    repetition.setTemplate(
        RecurringTemplate.builder()
            .payee("rent")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(100))
            .build());
    repetition.setId(1L);
    repetition.setAccountId(ACCOUNT_ID);
    lenient().when(repetitionQueries.byId(1L)).thenReturn(Optional.of(repetition));
    return repetition;
  }

  @SuppressWarnings("unchecked")
  private List<Transaction> written() {
    ArgumentCaptor<List<Transaction>> captor = ArgumentCaptor.forClass(List.class);
    verify(transactionWriter).insertAll(eq(ACCOUNT_ID), captor.capture(), any());
    return captor.getValue();
  }

  private List<LocalDate> writtenDates() {
    return written().stream().map(Transaction::getDate).toList();
  }

  @Test
  void everyPastOccurrenceIsMaterialized() {
    scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(writtenDates())
        .containsExactly(TODAY.minusDays(3), TODAY.minusDays(2), TODAY.minusDays(1), TODAY);
  }

  @Test
  void generationResumesFromTheLastOccurrence() {
    Repetition repetition = scheduled(TODAY.minusDays(10), new RepetitionEndNever());
    repetition.setLastOccurrenceDate(TODAY.minusDays(2));

    service.materializeById(1L);

    assertThat(writtenDates()).containsExactly(TODAY.minusDays(1), TODAY);
  }

  @Test
  void theLastOccurrenceAndTheNextDueDateAreRecorded() {
    Repetition repetition = scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.materializeById(1L);

    verify(repetitionQueries).recordProgress(repetition, TODAY, TODAY.plusDays(1));
  }

  @Test
  void anItemPastItsEndIsRecordedAsNeverDueAgain() {
    Repetition repetition = scheduled(TODAY.minusDays(10), new RepetitionEndAfterXTimes(3));

    service.materializeById(1L);

    verify(repetitionQueries).recordProgress(repetition, TODAY.minusDays(8), null);
  }

  @Test
  void catchingUpMaterializesOnlyWhatTheDueDateIndexLists() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    when(repetitionQueries.dueIds(account, TODAY)).thenReturn(List.of(1L));

    service.catchUp(account);

    verify(repetitionQueries, never()).all(any());
    verify(repetitionQueries).recordProgress(repetition, TODAY, TODAY.plusDays(1));
  }

  @Test
  void materializedOccurrencesCopyTheTemplateButNotItsId() {
    scheduled(TODAY.minusDays(1), new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(written())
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
    repetition.getTemplate().getTags().add(new Tag("housing"));
    when(tagService.resolve(ACCOUNT_ID, repetition.getTemplate().getTags()))
        .thenReturn(Map.of("housing", 9L));

    service.materializeById(1L);

    verify(transactionWriter).insertAll(eq(ACCOUNT_ID), any(), eq(Map.of("housing", 9L)));
    assertThat(written())
        .allSatisfy(
            t -> assertThat(t.getTags()).extracting(Tag::getName).containsExactly("housing"));
  }

  @Test
  void nothingHappensForAnUnknownRepetition() {
    when(repetitionQueries.byId(99L)).thenReturn(Optional.empty());

    service.materializeById(99L);

    verify(transactionWriter, never()).insertAll(anyLong(), any(), any());
  }

  @Test
  void generationStopsAtTheConfiguredEndDate() {
    scheduled(TODAY.minusDays(10), new RepetitionEndDate(TODAY.minusDays(8)));

    service.materializeById(1L);

    assertThat(writtenDates())
        .containsExactly(TODAY.minusDays(10), TODAY.minusDays(9), TODAY.minusDays(8));
  }

  @Test
  void anOccurrenceFallingTodayIsMaterialized() {
    scheduled(TODAY, new RepetitionEndNever());

    service.materializeById(1L);

    assertThat(writtenDates()).containsExactly(TODAY);
  }

  @Test
  void aFutureStartMaterializesNothingYetAndWritesNothing() {
    Repetition repetition = scheduled(TODAY.plusDays(3), new RepetitionEndNever());
    repetition.setNextDueDate(TODAY.plusDays(3));

    service.materializeById(1L);

    verify(transactionWriter, never()).insertAll(anyLong(), any(), any());
    verify(repetitionQueries, never()).recordProgress(any(), any(), any());
  }

  @Test
  void aCountStopsMaterializationAfterThatManyOccurrences() {
    scheduled(TODAY.minusDays(10), new RepetitionEndAfterXTimes(3));

    service.materializeById(1L);

    assertThat(written()).hasSize(3);
  }

  @Test
  void anOccurrenceAlreadyRecordedIsNotAddedAgain() {
    Repetition repetition = scheduled(TODAY.minusDays(2), new RepetitionEndNever());
    when(transactionQueries.matchKeys(ACCOUNT_ID, TODAY.minusDays(2), TODAY))
        .thenReturn(
            Set.of(
                Transaction.matchKey(
                    TODAY.minusDays(1), " Rent ", Money.money(100), TransactionType.EXPENSE)));

    service.materializeById(1L);

    assertThat(writtenDates()).containsExactly(TODAY.minusDays(2), TODAY);
    verify(repetitionQueries).recordProgress(repetition, TODAY, TODAY.plusDays(1));
  }

  @Test
  void todayIsTheOwnersDayNotTheServers() {
    Instant evening = LocalDate.of(2026, 12, 1).atTime(20, 0).toInstant(ZoneOffset.UTC);
    RepetitionService late =
        new RepetitionService(
            repetitionQueries,
            transactionQueries,
            transactionWriter,
            tagService,
            categoryService,
            accountLocks,
            Clock.fixed(evening, ZoneOffset.UTC));
    Repetition repetition = scheduled(LocalDate.of(2026, 12, 2), new RepetitionEndNever());
    repetition.setTimeZone("Pacific/Kiritimati");

    late.materializeById(1L);

    assertThat(writtenDates()).containsExactly(LocalDate.of(2026, 12, 2));
  }

  @Test
  void anOwnerInUtcWaitsForTheirOwnMidnight() {
    Instant evening = LocalDate.of(2026, 12, 1).atTime(20, 0).toInstant(ZoneOffset.UTC);
    RepetitionService late =
        new RepetitionService(
            repetitionQueries,
            transactionQueries,
            transactionWriter,
            tagService,
            categoryService,
            accountLocks,
            Clock.fixed(evening, ZoneOffset.UTC));
    scheduled(LocalDate.of(2026, 12, 2), new RepetitionEndNever());

    late.materializeById(1L);

    verify(transactionWriter, never()).insertAll(anyLong(), any(), any());
  }

  @Test
  void listingIncludesEndedRepetitionsFlaggedAsEnded() {
    Repetition ended =
        new Repetition(
            TODAY.minusDays(30),
            new RepetitionFrequencyDays(1),
            new RepetitionEndDate(TODAY.minusDays(20)));
    when(repetitionQueries.all(account)).thenReturn(List.of(ended));

    assertThat(service.getRepetitions(account)).containsExactly(ended);
    assertThat(ended.hasEndedBefore(TODAY)).isTrue();
  }

  @Test
  void updatingAnUnknownRepetitionIsReportedAsNotFound() {
    when(repetitionQueries.byId(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() ->
            service.updateByIdAndAccount(99L, account, scheduled(TODAY, new RepetitionEndNever())))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void deletingAnUnknownRepetitionIsReportedAsNotFound() {
    when(repetitionQueries.byId(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteByIdAndAccount(99L, account))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void deletingARepetitionDeletesItById() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    when(repetitionQueries.byId(1L, account)).thenReturn(Optional.of(repetition));

    service.deleteByIdAndAccount(1L, account);

    verify(repetitionQueries).delete(1L);
  }
}
