package me.t0fig.fintracker.utility;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.WrongFilePasswordException;

public final class CryptoUtilAesGcm {

  private static final String ALGORITHM = "AES/GCM/NoPadding";
  private static final String KEY_DERIVATION = "PBKDF2WithHmacSHA256";
  private static final int TAG_LENGTH_BIT = 128;
  private static final int IV_LENGTH_BYTE = 12;
  private static final int SALT_LENGTH_BYTE = 16;
  private static final int KEY_LENGTH = 256;
  private static final int ITERATION_COUNT = 600_000;
  private static final int LEGACY_ITERATION_COUNT = 65_536;
  private static final byte[] FORMAT_V2 = {'F', 'T', 'X', 2};
  private static final SecureRandom RANDOM = new SecureRandom();

  private CryptoUtilAesGcm() {}

  public static String encrypt(String password, String plainMessage) {
    try {
      byte[] salt = random(SALT_LENGTH_BYTE);
      byte[] iv = random(IV_LENGTH_BYTE);
      Cipher cipher = cipher(Cipher.ENCRYPT_MODE, key(password, salt, ITERATION_COUNT), iv);
      byte[] encrypted = cipher.doFinal(plainMessage.getBytes(UTF_8));
      byte[] file =
          ByteBuffer.allocate(FORMAT_V2.length + iv.length + salt.length + encrypted.length)
              .put(FORMAT_V2)
              .put(iv)
              .put(salt)
              .put(encrypted)
              .array();
      return Base64.getEncoder().encodeToString(file);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("File encryption failed!", e);
    }
  }

  public static String decrypt(String password, String cipherMessage) {
    byte[] file = decodeBase64(cipherMessage);
    boolean versioned =
        file.length > FORMAT_V2.length
            && Arrays.equals(file, 0, FORMAT_V2.length, FORMAT_V2, 0, FORMAT_V2.length);
    ByteBuffer buffer = ByteBuffer.wrap(file);
    if (versioned) {
      buffer.position(FORMAT_V2.length);
    }
    if (buffer.remaining() <= IV_LENGTH_BYTE + SALT_LENGTH_BYTE + TAG_LENGTH_BIT / 8) {
      throw notAnExport();
    }
    byte[] iv = new byte[IV_LENGTH_BYTE];
    byte[] salt = new byte[SALT_LENGTH_BYTE];
    buffer.get(iv).get(salt);
    byte[] encrypted = new byte[buffer.remaining()];
    buffer.get(encrypted);

    int[] iterationCounts =
        versioned
            ? new int[] {ITERATION_COUNT}
            : new int[] {ITERATION_COUNT, LEGACY_ITERATION_COUNT};
    for (int iterations : iterationCounts) {
      try {
        Cipher cipher = cipher(Cipher.DECRYPT_MODE, key(password, salt, iterations), iv);
        return new String(cipher.doFinal(encrypted), UTF_8);
      } catch (AEADBadTagException wrongKey) {
        continue;
      } catch (GeneralSecurityException e) {
        throw new IllegalStateException("File decryption failed!", e);
      }
    }
    throw new WrongFilePasswordException("Wrong password provided for file decryption!");
  }

  private static byte[] decodeBase64(String text) {
    try {
      return Base64.getDecoder().decode(text.replaceAll("\\s", ""));
    } catch (IllegalArgumentException e) {
      throw notAnExport();
    }
  }

  private static InvalidInputException notAnExport() {
    return new InvalidInputException("The file is not an encrypted Fintracker export!");
  }

  private static byte[] random(int length) {
    byte[] bytes = new byte[length];
    RANDOM.nextBytes(bytes);
    return bytes;
  }

  private static SecretKey key(String password, byte[] salt, int iterations)
      throws GeneralSecurityException {
    PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH);
    try {
      byte[] key = SecretKeyFactory.getInstance(KEY_DERIVATION).generateSecret(spec).getEncoded();
      return new SecretKeySpec(key, "AES");
    } finally {
      spec.clearPassword();
    }
  }

  private static Cipher cipher(int mode, SecretKey key, byte[] iv) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance(ALGORITHM);
    cipher.init(mode, key, new GCMParameterSpec(TAG_LENGTH_BIT, iv));
    return cipher;
  }
}
