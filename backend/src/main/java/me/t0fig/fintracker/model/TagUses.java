package me.t0fig.fintracker.model;

public record TagUses(long transactions, long recurring) {

  public static final TagUses NONE = new TagUses(0, 0);
}
