package me.t0fig.fintracker.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import me.t0fig.fintracker.exception.WrongFilePasswordException;
import org.junit.jupiter.api.Test;

class CryptoUtilAesGcmTest {

  private static final String PASSWORD = "correct horse battery staple";

  @Test
  void aRoundTripRestoresThePlaintext() {
    String encrypted = CryptoUtilAesGcm.encrypt(PASSWORD, "Name,Amount\ncoffee,4.5\n");

    assertThat(CryptoUtilAesGcm.decrypt(PASSWORD, encrypted))
        .isEqualTo("Name,Amount\ncoffee,4.5\n");
  }

  @Test
  void twoEncryptionsOfTheSameTextDiffer() {
    assertThat(CryptoUtilAesGcm.encrypt(PASSWORD, "x"))
        .isNotEqualTo(CryptoUtilAesGcm.encrypt(PASSWORD, "x"));
  }

  @Test
  void anExportMadeBeforeTheIterationIncreaseStillDecrypts() {
    String legacy = CryptoUtilAesGcm.encryptLegacy(PASSWORD, "old export");

    assertThat(CryptoUtilAesGcm.decrypt(PASSWORD, legacy)).isEqualTo("old export");
  }

  @Test
  void theWrongPasswordIsReportedAsSuch() {
    String encrypted = CryptoUtilAesGcm.encrypt(PASSWORD, "x");

    assertThatThrownBy(() -> CryptoUtilAesGcm.decrypt("wrong", encrypted))
        .isInstanceOf(WrongFilePasswordException.class);
  }

  @Test
  void textThatIsNotBase64IsReportedAsNotAnExport() {
    assertThatThrownBy(() -> CryptoUtilAesGcm.decrypt(PASSWORD, "plain, unencrypted csv"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not an encrypted");
  }

  @Test
  void base64TooShortToHoldAnExportIsReportedAsNotAnExport() {
    String tooShort = Base64.getEncoder().encodeToString(new byte[20]);

    assertThatThrownBy(() -> CryptoUtilAesGcm.decrypt(PASSWORD, tooShort))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
