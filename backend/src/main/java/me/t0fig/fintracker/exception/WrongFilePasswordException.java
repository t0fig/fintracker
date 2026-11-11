package me.t0fig.fintracker.exception;

public class WrongFilePasswordException extends RuntimeException {

  public WrongFilePasswordException(String message) {
    super(message);
  }
}
