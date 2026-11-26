package me.t0fig.fintracker.utility;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.WrongFilePasswordException;

public class CryptoUtilAesGcm {

  private static final String ALGORITHM = "AES/GCM/NoPadding";
  private static final String FACTORY_INSTANCE = "PBKDF2WithHmacSHA256";
  private static final int TAG_LENGTH_BIT = 128;
  private static final int IV_LENGTH_BYTE = 12;
  private static final int SALT_LENGTH_BYTE = 16;
  private static final String ALGORITHM_TYPE = "AES";
  private static final int KEY_LENGTH = 256;
  private static final int ITERATION_COUNT = 600_000;
  private static final int LEGACY_ITERATION_COUNT = 65_536;
  private static final Charset UTF_8 = StandardCharsets.UTF_8;

  public static byte[] getRandomNonce(int length) {
    byte[] nonce = new byte[length];
    new SecureRandom().nextBytes(nonce);
    return nonce;
  }

  public static SecretKey getSecretKey(String password, byte[] salt)
      throws NoSuchAlgorithmException, InvalidKeySpecException {
    return getSecretKey(password, salt, ITERATION_COUNT);
  }

  private static SecretKey getSecretKey(String password, byte[] salt, int iterations)
      throws NoSuchAlgorithmException, InvalidKeySpecException {
    KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH);

    SecretKeyFactory factory = SecretKeyFactory.getInstance(FACTORY_INSTANCE);
    return new SecretKeySpec(factory.generateSecret(spec).getEncoded(), ALGORITHM_TYPE);
  }

  public static String encrypt(String password, String plainMessage) {
    return encrypt(password, plainMessage, ITERATION_COUNT);
  }

  static String encryptLegacy(String password, String plainMessage) {
    return encrypt(password, plainMessage, LEGACY_ITERATION_COUNT);
  }

  private static String encrypt(String password, String plainMessage, int iterations) {
    try {
      byte[] salt = getRandomNonce(SALT_LENGTH_BYTE);
      SecretKey secretKey = getSecretKey(password, salt, iterations);

      byte[] iv = getRandomNonce(IV_LENGTH_BYTE);
      Cipher cipher = initCipher(Cipher.ENCRYPT_MODE, secretKey, iv);

      byte[] encryptedMessageByte = cipher.doFinal(plainMessage.getBytes(UTF_8));

      byte[] cipherByte =
          ByteBuffer.allocate(iv.length + salt.length + encryptedMessageByte.length)
              .put(iv)
              .put(salt)
              .put(encryptedMessageByte)
              .array();
      return Base64.getEncoder().encodeToString(cipherByte);
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("File encryption failed!", e);
    }
  }

  public static String decrypt(String password, String cipherMessage) {
    byte[] iv = new byte[IV_LENGTH_BYTE];
    byte[] salt = new byte[SALT_LENGTH_BYTE];
    byte[] encryptedByte;
    try {
      ByteBuffer byteBuffer =
          ByteBuffer.wrap(Base64.getMimeDecoder().decode(cipherMessage.strip().getBytes(UTF_8)));
      if (byteBuffer.remaining() <= IV_LENGTH_BYTE + SALT_LENGTH_BYTE + TAG_LENGTH_BIT / 8) {
        throw new InvalidInputException("too short");
      }
      byteBuffer.get(iv);
      byteBuffer.get(salt);
      encryptedByte = new byte[byteBuffer.remaining()];
      byteBuffer.get(encryptedByte);
    } catch (IllegalArgumentException e) {
      throw new InvalidInputException("The file is not an encrypted Fintracker export!");
    }
    for (int iterations : new int[] {ITERATION_COUNT, LEGACY_ITERATION_COUNT}) {
      try {
        Cipher cipher =
            initCipher(Cipher.DECRYPT_MODE, getSecretKey(password, salt, iterations), iv);
        return new String(cipher.doFinal(encryptedByte), UTF_8);
      } catch (AEADBadTagException e) {
        continue;
      } catch (GeneralSecurityException e) {
        throw new IllegalStateException("File decryption failed!", e);
      }
    }
    throw new WrongFilePasswordException("Wrong password provided for file decryption!");
  }

  private static Cipher initCipher(int mode, SecretKey secretKey, byte[] iv)
      throws InvalidKeyException,
          InvalidAlgorithmParameterException,
          NoSuchPaddingException,
          NoSuchAlgorithmException {
    Cipher cipher = Cipher.getInstance(ALGORITHM);
    cipher.init(mode, secretKey, new GCMParameterSpec(TAG_LENGTH_BIT, iv));
    return cipher;
  }
}
