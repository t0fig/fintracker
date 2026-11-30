package me.t0fig.fintracker.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.Set;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.TagDTO;

@Entity
@Table(name = "tags")
@Data
@NoArgsConstructor
@ToString(exclude = {"account", "transactions"})
public class Tag {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @Size(max = 255, message = "Tag name must be at most 255 characters!")
  private String name;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "account_id")
  private Account account;

  @ManyToMany(mappedBy = "tags")
  private Set<Transaction> transactions = new HashSet<>();

  public Tag(@NonNull String name) {
    this.name = name;
  }

  public TagDTO toDTO() {
    return new TagDTO(id, name, null);
  }

  public TagDTO toDTO(long transactionCount) {
    return new TagDTO(id, name, transactionCount);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Tag)) {
      return false;
    }
    return id != null && id.equals(((Tag) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
