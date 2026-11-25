package me.t0fig.fintracker.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.TransactionDTO;

@Entity
@Table(name = "transactions")
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"account"})
public class Transaction {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "account")
  private Account account;

  @ManyToMany(
      mappedBy = "transactions",
      cascade = {CascadeType.MERGE, CascadeType.REFRESH})
  @NonNull
  @Builder.Default
  private Set<Tag> tags = new LinkedHashSet<>();

  @NonNull @Builder.Default private LocalDate date = LocalDate.now();

  @NonNull
  @Size(max = 255, message = "Transaction name must be at most 255 characters!")
  private String name;

  @Enumerated(EnumType.STRING)
  @NonNull
  @Builder.Default
  private Category category = Category.EXPENSE;

  @NonNull
  @Column(precision = 19, scale = 2)
  @DecimalMax(
      value = "100000000000000000",
      inclusive = false,
      message = "Transaction amount must be less than 100000000000000000!")
  private BigDecimal amount;

  @NonNull
  @Builder.Default
  @Size(max = 255, message = "Transaction description must be at most 255 characters!")
  private String description = "";

  public Transaction(Transaction transaction) {
    this.id = transaction.id;
    this.account = transaction.account;
    this.category = transaction.category;
    this.name = transaction.name;
    this.tags = transaction.tags;
    this.amount = transaction.amount;
    this.date = transaction.date;
    this.description = transaction.description;
  }

  public void addTag(Tag tag) {
    tags.add(tag);
    tag.getTransactions().add(this);
  }

  public void removeTag(Tag tag) {
    tags.remove(tag);
    tag.getTransactions().remove(this);
  }

  public void removeTags(Set<Tag> toRemove) {
    List.copyOf(toRemove).forEach(this::removeTag);
  }

  public TransactionDTO toDTO() {
    return new TransactionDTO(
        id,
        name,
        description,
        category.getCategoryId(),
        amount,
        tags.stream().map(Tag::getName).toList(),
        date);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Transaction)) {
      return false;
    }
    return id != null && id.equals(((Transaction) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
