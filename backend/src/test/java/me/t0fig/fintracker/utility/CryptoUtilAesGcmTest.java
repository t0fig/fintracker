package me.t0fig.fintracker.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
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

  // Produced by the encryption code before the format carried a version: one at
  // the original 65,536 PBKDF2 iterations, one at 600,000. Password "correct horse".
  private static final String LEGACY_65536 =
      "/fX/dy/HHQxRklg4QY4+HstY/HzNLtkImr1h//7WEmXRoYeJT9IqiY2BZ44O9uMrkOTRsTbU";
  private static final String UNVERSIONED_600000 =
      "01OoMsFY+GNPNVblZZTwHHxRz3i4iXqjou+XfabZReUMmrzlvfZ8t+nWgyD8fN0SzEWQGWU2pqP4";

  @Test
  void exportsMadeBeforeTheFormatWasVersionedStillDecrypt() {
    assertThat(CryptoUtilAesGcm.decrypt("correct horse", LEGACY_65536)).isEqualTo("old export");
    assertThat(CryptoUtilAesGcm.decrypt("correct horse", UNVERSIONED_600000))
        .isEqualTo("recent export");
  }

  @Test
  void aNewExportCarriesTheFormatVersion() {
    byte[] file = Base64.getDecoder().decode(CryptoUtilAesGcm.encrypt(PASSWORD, "x"));

    assertThat(Arrays.copyOf(file, 4)).containsExactly('F', 'T', 'X', 2);
  }

  @Test
  void aPlainCsvSentAsEncryptedIsReportedAsNotAnExportRatherThanAWrongPassword() {
    String plainCsv =
        "Name,Category,Amount,Tags,Description,Date\ncoffee,EXPENSE,4.50,,,01.11.2026";

    assertThatThrownBy(() -> CryptoUtilAesGcm.decrypt(PASSWORD, plainCsv))
        .isNotInstanceOf(WrongFilePasswordException.class)
        .hasMessageContaining("not an encrypted");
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
