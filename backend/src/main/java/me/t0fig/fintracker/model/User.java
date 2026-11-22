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
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.UserDTO;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
@ToString
@EqualsAndHashCode
public class User {

  @Column(unique = true)
  String keycloakId;

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  private String username;

  @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<Account> accounts = new ArrayList<>();

  @OneToOne
  @JoinColumn(name = "current_account_id")
  private Account currentAccount;

  @Transient private Instant sessionExpiryTime;

  public User(@NonNull String username, @NonNull String keyCloakId) {
    this.username = username;
    this.keycloakId = keyCloakId;
    Account account = new Account("DEFAULT");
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

  public UserDTO toDTO() {
    return new UserDTO(
        username, currentAccount == null ? null : currentAccount.getName(), sessionExpiryTime);
  }
}
