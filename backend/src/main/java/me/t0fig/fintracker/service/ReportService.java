package me.t0fig.fintracker.service;

import com.itextpdf.html2pdf.HtmlConverter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map.Entry;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Service
@Transactional(readOnly = true)
public class ReportService {

  TemplateEngine templateEngine;
  TransactionService transactionService;

  public ReportService(TemplateEngine templateEngine, TransactionService transactionService) {
    this.templateEngine = templateEngine;
    this.transactionService = transactionService;
  }

  public ByteArrayOutputStream generateReport(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {

    List<Transaction> transactions =
        transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            account, startDate, endDate, category, tags, minAmount, maxAmount);
    List<RecordTransaction> recordTransactions =
        transactions.stream().map(RecordTransaction::new).toList();
    BigDecimal income =
        transactionService.getIncomeByAccountDuringByTagsBetweenAmount(
            account, startDate, endDate, tags, minAmount, maxAmount);
    BigDecimal spending =
        transactionService.getSpendingByAccountDuringByTagsBetweenAmount(
            account, startDate, endDate, tags, minAmount, maxAmount);
    BigDecimal saved = income.subtract(spending);
    String timePeriod = "all time";
    if (startDate != null && endDate != null) {
      timePeriod =
          startDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
              + " - "
              + endDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    } else if (startDate != null) {
      timePeriod = "since " + startDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    } else if (endDate != null) {
      timePeriod = "until " + endDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }
    String categoryName = "all";
    if (category != null) {
      categoryName = Category.fromId(category).name();
    }
    String tagsString = "none";
    if (tags != null) {
      tagsString = String.join(", ", tags);
    }
    String amount = "none";
    if (minAmount != null && maxAmount != null) {
      amount = minAmount + " - " + maxAmount;
    } else if (minAmount != null) {
      amount = ">= " + minAmount;
    } else if (maxAmount != null) {
      amount = "<= " + maxAmount;
    }

    String biggestSpending = "none";
    if (!transactions.isEmpty()) {
      Transaction biggestSpendingTransaction =
          transactions.stream().max(Comparator.comparing(Transaction::getAmount)).get();
      biggestSpending =
          biggestSpendingTransaction.getName()
              + ", "
              + biggestSpendingTransaction
                  .getDate()
                  .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
              + ", "
              + biggestSpendingTransaction.getAmount();
    }
    String top5DaysBySpentAmount = "none";
    if (!transactions.isEmpty()) {
      top5DaysBySpentAmount =
          transactions.stream()
              .collect(
                  Collectors.groupingBy(
                      Transaction::getDate,
                      Collectors.reducing(
                          BigDecimal.ZERO, Transaction::getAmount, BigDecimal::add)))
              .entrySet()
              .stream()
              .sorted(Entry.comparingByValue(Comparator.reverseOrder()))
              .limit(5)
              .map(
                  e ->
                      String.format(
                          "%s (spent %s)",
                          e.getKey().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                          e.getValue()))
              .collect(Collectors.joining(", "));
    }
    String top5TagsBySpentAmount = "none";
    if (!transactions.isEmpty()) {
      top5TagsBySpentAmount =
          transactions.stream()
              .flatMap(t -> t.getTags().stream())
              .collect(
                  Collectors.groupingBy(
                      Tag::getName,
                      Collectors.reducing(
                          BigDecimal.ZERO,
                          tag ->
                              transactions.stream()
                                  .filter(t -> t.getTags().contains(tag))
                                  .map(Transaction::getAmount)
                                  .reduce(BigDecimal.ZERO, BigDecimal::add),
                          BigDecimal::add)))
              .entrySet()
              .stream()
              .sorted(Entry.comparingByValue(Comparator.reverseOrder()))
              .limit(5)
              .map(e -> String.format("%s (spent %s)", e.getKey(), e.getValue()))
              .collect(Collectors.joining(", "));
    }
    String top5TagsByFrequecy = "none";
    if (!transactions.isEmpty()) {
      top5TagsByFrequecy =
          transactions.stream()
              .flatMap(t -> t.getTags().stream())
              .collect(Collectors.groupingBy(Tag::getName, Collectors.counting()))
              .entrySet()
              .stream()
              .sorted(Entry.comparingByValue(Comparator.reverseOrder()))
              .limit(5)
              .map(e -> String.format("%s (%s times)", e.getKey(), e.getValue()))
              .collect(Collectors.joining(", "));
    }

    Context ct = new Context();
    ct.setVariable("transactions", recordTransactions);
    ct.setVariable("time_period", timePeriod);
    ct.setVariable("categories", categoryName);
    ct.setVariable("tags", tagsString);
    ct.setVariable("amount", amount);
    ct.setVariable("income", income);
    ct.setVariable("spending", spending);
    ct.setVariable("saved", saved);
    ct.setVariable("days_by_amount", top5DaysBySpentAmount);
    ct.setVariable("biggest_spending", biggestSpending);
    ct.setVariable("tags_by_amount", top5TagsBySpentAmount);
    ct.setVariable("tags_by_frequency", top5TagsByFrequecy);

    String htmlContent = templateEngine.process("report.html", ct);
    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

    HtmlConverter.convertToPdf(htmlContent, outputStream);
    return outputStream;
  }

  private record RecordTransaction(
      Long id, String name, String category, BigDecimal amount, String tags, String date) {

    public RecordTransaction(Transaction transaction) {
      this(
          transaction.getId(),
          transaction.getName(),
          transaction.getCategory().name(),
          transaction.getAmount(),
          transaction.getTags().stream().map(Tag::getName).collect(Collectors.joining(", ")),
          transaction.getDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
    }
  }
}
