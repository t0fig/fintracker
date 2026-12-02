package me.t0fig.fintracker.model;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.UserDTO;

@Data
@NoArgsConstructor
@ToString(exclude = {"accounts", "currentAccount"})
public class User {

  public static final String FIRST_ACCOUNT_NAME = "Personal";
  public static final String DEFAULT_TIME_ZONE = "UTC";

  private Long id;

  private String keycloakId;

  private String username;

  private String timeZone = DEFAULT_TIME_ZONE;

  private List<Account> accounts = new ArrayList<>();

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

  public ZoneId zone() {
    return zoneOf(timeZone);
  }

  public static ZoneId zoneOf(String timeZone) {
    try {
      return ZoneId.of(timeZone);
    } catch (DateTimeException | NullPointerException e) {
      return ZoneOffset.UTC;
    }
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
