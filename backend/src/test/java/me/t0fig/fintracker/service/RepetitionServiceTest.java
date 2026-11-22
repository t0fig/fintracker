package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RepetitionServiceTest {

  private static final LocalDate TODAY = LocalDate.now();

  @Mock private RepetitionRepository repetitionRepository;
  @Mock private AccountRepository accountRepository;
  @Mock private TransactionRepository transactionRepository;
  @Mock private TagRepository tagRepository;

  private RepetitionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new RepetitionService(
            repetitionRepository, accountRepository, transactionRepository, tagRepository);
    account = new Account("main");
    when(transactionRepository.save(any(Transaction.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
  }

  private Repetition scheduled(LocalDate startDate, RepetitionEnd end) {
    Repetition repetition = new Repetition(startDate, new RepetitionFrequencyDays(1), end);
    repetition.setTransaction(
        Transaction.builder()
            .name("rent")
            .category(Category.EXPENSE)
            .amount(me.t0fig.fintracker.Money.money(100))
            .build());
    account.addRepetition(repetition);
    when(repetitionRepository.findAll()).thenReturn(List.of(repetition));
    return repetition;
  }

  @Test
  void everyPastOccurrenceIsMaterialized() {
    scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.repeatTransactions();

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .contains(TODAY.minusDays(3), TODAY.minusDays(2), TODAY.minusDays(1))
        .doesNotContain(TODAY.minusDays(4), TODAY.plusDays(1));
  }

  @Test
  void generationResumesFromTheLastOccurrence() {
    Repetition repetition = scheduled(TODAY.minusDays(10), new RepetitionEndNever());
    repetition.setLastOccurrenceDate(TODAY.minusDays(2));

    service.repeatTransactions();

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .contains(TODAY.minusDays(1))
        .doesNotContain(TODAY.minusDays(10), TODAY.minusDays(2));
  }

  @Test
  void theLastOccurrenceDateIsAdvanced() {
    Repetition repetition = scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.repeatTransactions();

    assertThat(repetition.getLastOccurrenceDate()).isIn(TODAY.minusDays(1), TODAY);
  }

  @Test
  void materializedOccurrencesCopyTheTemplateButNotItsId() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    repetition.getTransaction().setId(42L);

    service.repeatTransactions();

    assertThat(account.getTransactions())
        .isNotEmpty()
        .allSatisfy(
            t -> {
              assertThat(t.getId()).isNull();
              assertThat(t.getName()).isEqualTo("rent");
              assertThat(t.getAmount()).isEqualTo(me.t0fig.fintracker.Money.money(100));
            });
  }

  @Test
  void materializedOccurrencesCarryTheTemplateTags() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    repetition.getTransaction().addTag(new Tag("housing"));

    service.repeatTransactions();

    assertThat(account.getTransactions())
        .isNotEmpty()
        .allSatisfy(
            t ->
                assertThat(t.getTags().stream().map(Tag::getName).toList())
                    .isEqualTo(List.of("housing")));
  }

  @Test
  void nothingHappensWithoutRepetitions() {
    when(repetitionRepository.findAll()).thenReturn(List.of());

    service.repeatTransactions();

    verify(transactionRepository, never()).save(any(Transaction.class));
    verify(accountRepository, never()).save(any(Account.class));
  }

  @Test
  void generationStopsAtTheConfiguredEndDate() {
    scheduled(TODAY.minusDays(10), new RepetitionEndDate(TODAY.minusDays(8)));

    service.repeatTransactions();

    assertThat(account.getTransactions())
        .extracting(Transaction::getDate)
        .containsExactly(TODAY.minusDays(10), TODAY.minusDays(9), TODAY.minusDays(8));
  }

  @Test
  void anOccurrenceFallingTodayIsMaterialized() {
    scheduled(TODAY, new RepetitionEndNever());

    service.repeatTransactions();

    assertThat(account.getTransactions()).extracting(Transaction::getDate).containsExactly(TODAY);
  }

  @Test
  void aFutureStartMaterializesNothingYet() {
    scheduled(TODAY.plusDays(3), new RepetitionEndNever());

    service.repeatTransactions();

    assertThat(account.getTransactions()).isEmpty();
  }

  @Test
  void aCountStopsMaterializationAfterThatManyOccurrences() {
    scheduled(TODAY.minusDays(10), new RepetitionEndAfterXTimes(3));

    service.repeatTransactions();

    assertThat(account.getTransactions()).hasSize(3);
  }

  @Test
  void aSecondRunAddsNothingNew() {
    scheduled(TODAY.minusDays(3), new RepetitionEndNever());

    service.repeatTransactions();
    int afterFirstRun = account.getTransactions().size();
    service.repeatTransactions();

    assertThat(account.getTransactions()).hasSize(afterFirstRun);
  }

  @Test
  @Disabled("known-issues S3: getActiveRepetitions returns every repetition, ended ones included")
  void getActiveRepetitionsExcludesEndedOnes() {
    Repetition ended =
        new Repetition(
            TODAY.minusDays(30),
            new RepetitionFrequencyDays(1),
            new RepetitionEndDate(TODAY.minusDays(20)));
    when(repetitionRepository.findAllByAccount(account)).thenReturn(List.of(ended));

    assertThat(service.getActiveRepetitions(account)).isEmpty();
  }

  @Test
  void updatingAnUnknownRepetitionIsReportedAsNotFound() {
    when(repetitionRepository.findByIdAndAccount(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                service.updateByIdAndAccount(
                    99L, account, scheduled(TODAY, new RepetitionEndNever())))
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
  void deletingARepetitionDetachesItsTagsAndLeavesTheAccount() {
    Repetition repetition = scheduled(TODAY.minusDays(1), new RepetitionEndNever());
    repetition.setId(1L);
    Tag tag = new Tag("housing");
    tag.setId(7L);
    repetition.getTransaction().addTag(tag);
    when(repetitionRepository.findByIdAndAccount(1L, account)).thenReturn(Optional.of(repetition));

    service.deleteByIdAndAccount(1L, account);

    assertThat(repetition.getTransaction().getTags()).isEmpty();
    assertThat(account.getRepetitions()).doesNotContain(repetition);
  }
}
