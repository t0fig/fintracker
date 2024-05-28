package me.t0fig.fintracker.model.dto;

public record ErrorDTO(Integer status, String message, Long timestamp) {

  public ErrorDTO(Integer status, String message) {
    this(status, message, System.currentTimeMillis());
  }
}
