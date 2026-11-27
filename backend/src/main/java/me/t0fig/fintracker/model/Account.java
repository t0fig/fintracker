package me.t0fig.fintracker.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.AccountDTO;

@Entity
@Table(name = "accounts")
@Data
@NoArgsConstructor
@ToString(exclude = {"owner", "tags", "categories", "repetitions", "transactions"})
public class Account {

  public static final String DEFAULT_CURRENCY = "USD";

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @Size(max = 255, message = "Account name must be at most 255 characters!")
  private String name;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "owner_id")
  private User owner;

  @Size(min = 3, max = 3, message = "Account currency must be a 3-letter ISO code!")
  private String currency = DEFAULT_CURRENCY;

  @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Tag> tags = new ArrayList<>();

  @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("position, id")
  private List<Category> categories = new ArrayList<>();

  @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Repetition> repetitions = new ArrayList<>();

  @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Transaction> transactions = new ArrayList<>();

  public Account(@NonNull String name) {
    this.name = name;
    Category.defaults().forEach(this::addCategory);
  }

  public void addTag(Tag tag) {
    tags.add(tag);
    tag.setAccount(this);
  }

  public void removeTag(Tag tag) {
    tags.remove(tag);
    tag.setAccount(null);
  }

  public void addCategory(Category category) {
    categories.add(category);
    category.setAccount(this);
  }

  public void removeCategory(Category category) {
    categories.remove(category);
    category.setAccount(null);
  }

  public void addRepetition(Repetition repetition) {
    repetitions.add(repetition);
    repetition.setAccount(this);
  }

  public void removeRepetition(Repetition repetition) {
    repetitions.remove(repetition);
    repetition.setAccount(null);
  }

  public void addTransaction(Transaction transaction) {
    transactions.add(transaction);
    transaction.setAccount(this);
  }

  public void removeTransaction(Transaction transaction) {
    transactions.remove(transaction);
    transaction.setAccount(null);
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
