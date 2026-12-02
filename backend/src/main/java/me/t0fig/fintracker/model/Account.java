package me.t0fig.fintracker.model;

import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.AccountDTO;

@Data
@NoArgsConstructor
@ToString(exclude = {"owner", "categories"})
public class Account {

  public static final String DEFAULT_CURRENCY = "USD";

  private Long id;

  @Size(max = 255, message = "Account name must be at most 255 characters!")
  private String name;

  private User owner;

  @Size(min = 3, max = 3, message = "Account currency must be a 3-letter ISO code!")
  private String currency = DEFAULT_CURRENCY;

  private List<Category> categories = new ArrayList<>();

  public Account(@NonNull String name) {
    this.name = name;
    categories.addAll(Category.defaults());
  }

  public void addCategory(Category category) {
    categories.add(category);
  }

  public ZoneId zone() {
    return owner == null ? ZoneOffset.UTC : owner.zone();
  }

  public LocalDate today(Clock clock) {
    return LocalDate.now(clock.withZone(zone()));
  }

  public AccountDTO toDTO() {
    return new AccountDTO(id, name, currency);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Account)) {
      return false;
    }
    return id != null && id.equals(((Account) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
