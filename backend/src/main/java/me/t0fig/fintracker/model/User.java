package me.t0fig.fintracker.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.UserDTO;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@ToString(exclude = {"accounts", "currentAccount"})
public class User {

  public static final String FIRST_ACCOUNT_NAME = "Personal";

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @Column(unique = true)
  private String keycloakId;

  private String username;

  @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Account> accounts = new ArrayList<>();

  @OneToOne
  @JoinColumn(name = "current_account_id")
  private Account currentAccount;

  public User(@NonNull String username, @NonNull String keycloakId) {
    this.username = username;
    this.keycloakId = keycloakId;
    Account account = new Account(FIRST_ACCOUNT_NAME);
    this.addAccount(account);
    currentAccount = account;
  }

  public void addAccount(Account account) {
    accounts.add(account);
    account.setOwner(this);
  }

  public void removeAccount(Account account) {
    accounts.remove(account);
    account.setOwner(null);
  }

  public UserDTO toDTO(Instant sessionExpiryTime) {
    return new UserDTO(
        username, currentAccount == null ? null : currentAccount.getName(), sessionExpiryTime);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof User)) {
      return false;
    }
    return id != null && id.equals(((User) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
