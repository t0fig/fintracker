package me.t0fig.fintracker.exception;

public class ForbiddenException extends RuntimeException {

  public ForbiddenException() {
    super("This client may not call this endpoint!");
  }
}
