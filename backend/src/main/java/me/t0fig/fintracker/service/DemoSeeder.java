package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyMonths;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DemoSeeder {

  public static final int MONTHS = 12;

  private static final long SEED = 20261206L;

  private final TransactionService transactionService;
  private final RepetitionService repetitionService;
  private final CategoryService categoryService;
  private final Clock clock;

  public DemoSeeder(
      TransactionService transactionService,
      RepetitionService repetitionService,
      CategoryService categoryService,
      Clock clock) {
    this.transactionService = transactionService;
    this.repetitionService = repetitionService;
    this.categoryService = categoryService;
    this.clock = clock;
  }

  public void seed(User user) {
    Account account = user.getCurrentAccount();
    LocalDate today = LocalDate.now(clock.withZone(user.zone()));
    YearMonth first = YearMonth.from(today).minusMonths(MONTHS - 1);
    setLimits(account);
    addRecurring(account, first);
    transactionService.addAll(account, everyday(today, first));
  }

  private void setLimits(Account account) {
    for (Category category : categoryService.getAllByAccount(account)) {
      BigDecimal limit =
          switch (category.getName()) {
            case "Groceries" -> money(400);
            case "Eating out" -> money(150);
            case "Shopping" -> money(120);
            case "Entertainment" -> money(60);
            default -> null;
          };
      if (limit != null) {
        category.setMonthlyLimit(limit);
        categoryService.updateByIdAndAccount(category.getId(), account, category);
      }
    }
  }

  private void addRecurring(Account account, YearMonth first) {
    recurring(account, first.atDay(1), "Rent", "Rent", TransactionType.EXPENSE, money(1150));
    recurring(
        account, first.atDay(5), "City Power", "Utilities", TransactionType.EXPENSE, money(78));
    recurring(
        account, first.atDay(12), "FiberNet", "Utilities", TransactionType.EXPENSE, cents(3999));
    recurring(account, first.atDay(3), "FitLife Gym", "Health", TransactionType.EXPENSE, money(29));
    recurring(
        account, first.atDay(9), "Spotify", "Subscriptions", TransactionType.EXPENSE, cents(1099));
    recurring(
        account, first.atDay(17), "Netflix", "Subscriptions", TransactionType.EXPENSE, cents(1549));
    recurring(
        account,
        first.atDay(20),
        "Mobile plan",
        "Subscriptions",
        TransactionType.EXPENSE,
        money(25));
    recurring(account, first.atDay(1), "Acme Corp", "Salary", TransactionType.INCOME, money(3200));
  }

  private void recurring(
      Account account,
      LocalDate start,
      String payee,
      String category,
      TransactionType type,
      BigDecimal amount) {
    Repetition repetition =
        new Repetition(start, new RepetitionFrequencyMonths(1), new RepetitionEndNever());
    repetition.setTemplate(
        RecurringTemplate.builder()
            .payee(payee)
            .type(type)
            .category(Category.named(category))
            .amount(amount)
            .build());
    repetitionService.add(account, repetition);
  }

  List<Transaction> everyday(LocalDate today, YearMonth first) {
    Random random = new Random(SEED);
    List<Transaction> rows = new ArrayList<>();
    YearMonth current = YearMonth.from(today);
    for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
      int days = month.equals(current) ? today.getDayOfMonth() : month.lengthOfMonth();
      MonthRows m = new MonthRows(month, days, random, rows);
      if (month.equals(current)) {
        currentMonth(m);
      } else {
        pastMonth(m, month.equals(first.plusMonths(6)));
      }
    }
    uncategorised(today, rows);
    return rows;
  }

  private static void pastMonth(MonthRows m, boolean trip) {
    int trips = 6 + m.random.nextInt(3);
    for (int i = 0; i < trips; i++) {
      m.add(m.pick("Lidl", "Aldi", "Whole Foods", "Farmers market"), "Groceries", 18, 82);
    }
    for (int i = 0, n = 3 + m.random.nextInt(4); i < n; i++) {
      m.add(m.pick("Bistro Central", "Sushi Go", "Pizza Roma", "Taco Stand"), "Eating out", 14, 46);
    }
    for (int i = 0, n = 4 + m.random.nextInt(5); i < n; i++) {
      m.add("Café Lumière", "Eating out", 3, 7);
    }
    m.add("Metro pass", "Public transport", 49, 49, 1);
    for (int i = 0, n = 1 + m.random.nextInt(2); i < n; i++) {
      m.add("Shell", "Car", 38, 66);
    }
    for (int i = 0, n = 1 + m.random.nextInt(3); i < n; i++) {
      m.add(m.pick("Amazon", "IKEA", "Zara", "Bookshop"), "Shopping", 12, 70);
    }
    if (m.random.nextInt(3) == 0) {
      m.add(m.pick("Cineplex", "City Theatre", "Jazz Club"), "Entertainment", 18, 48);
    }
    if (m.random.nextInt(2) == 0) {
      m.add("Pharmacy", "Health", 8, 32);
    }
    m.add("Bank fee", "Fees", 4, 4, m.days);
    if (m.month.getMonthValue() % 3 == 0) {
      m.income("Freelance design", "Side income", 450, 900);
    }
    if (trip) {
      Set<Tag> tags = new LinkedHashSet<>(List.of(new Tag("Lisbon trip")));
      m.add("TAP Air Portugal", "Entertainment", 310, 310, 10, tags);
      m.add("Hotel Lisboa", "Entertainment", 420, 420, 14, tags);
      m.add("Time Out Market", "Eating out", 32, 32, 15, tags);
      m.add("Pastéis de Belém", "Eating out", 9, 9, 16, tags);
    }
  }

  private static void currentMonth(MonthRows m) {
    BigDecimal groceries = money(400).multiply(BigDecimal.valueOf(0.55));
    m.spread("Groceries", groceries, "Lidl", "Whole Foods", "Aldi", "Farmers market");
    BigDecimal eatingOut = money(150).multiply(BigDecimal.valueOf(0.88));
    m.spread("Eating out", eatingOut, "Bistro Central", "Café Lumière", "Sushi Go");
    m.add("Zara", "Shopping", 96, 96, m.days);
    m.add("Amazon", "Shopping", 42, 42, Math.max(1, m.days - 1));
    m.add("Metro pass", "Public transport", 49, 49, 1);
    m.add("Shell", "Car", 52, 52, m.days);
    m.add("Cineplex", "Entertainment", 24, 24, Math.max(1, m.days - 2));
  }

  private static void uncategorised(LocalDate today, List<Transaction> rows) {
    rows.add(plain(today, "PayPal *MARKETPLACE", cents(2350)));
    rows.add(plain(today.minusDays(2), "SQ *CORNER STORE", cents(720)));
    rows.add(plain(today.minusDays(4), "Venmo", money(40)));
  }

  private static Transaction plain(LocalDate date, String payee, BigDecimal amount) {
    return Transaction.builder().date(date).payee(payee).amount(amount).build();
  }

  private static BigDecimal money(long units) {
    return BigDecimal.valueOf(units).setScale(2, RoundingMode.HALF_UP);
  }

  private static BigDecimal cents(long cents) {
    return BigDecimal.valueOf(cents, 2);
  }

  private static final class MonthRows {

    private final YearMonth month;
    private final int days;
    private final Random random;
    private final List<Transaction> rows;

    private MonthRows(YearMonth month, int days, Random random, List<Transaction> rows) {
      this.month = month;
      this.days = days;
      this.random = random;
      this.rows = rows;
    }

    private String pick(String... payees) {
      return payees[random.nextInt(payees.length)];
    }

    private void add(String payee, String category, int min, int max) {
      add(payee, category, min, max, 1 + random.nextInt(days));
    }

    private void add(String payee, String category, int min, int max, int day) {
      add(payee, category, min, max, day, new LinkedHashSet<>());
    }

    private void add(String payee, String category, int min, int max, int day, Set<Tag> tags) {
      rows.add(
          Transaction.builder()
              .date(month.atDay(Math.min(day, days)))
              .payee(payee)
              .category(Category.named(category))
              .amount(amount(min, max))
              .tags(new LinkedHashSet<>(tags))
              .build());
    }

    private void income(String payee, String category, int min, int max) {
      rows.add(
          Transaction.builder()
              .date(month.atDay(1 + random.nextInt(days)))
              .payee(payee)
              .type(TransactionType.INCOME)
              .category(Category.named(category))
              .amount(amount(min, max))
              .build());
    }

    private void spread(String category, BigDecimal total, String... payees) {
      int count = Math.min(payees.length, Math.max(1, days / 3));
      BigDecimal each = total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
      for (int i = 0; i < count; i++) {
        rows.add(
            Transaction.builder()
                .date(month.atDay(1 + (i * days) / count))
                .payee(payees[i])
                .category(Category.named(category))
                .amount(each)
                .build());
      }
    }

    private BigDecimal amount(int min, int max) {
      int cents = min * 100 + (max > min ? random.nextInt((max - min) * 100) : 0);
      return BigDecimal.valueOf(cents, 2);
    }
  }
}
