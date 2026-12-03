package me.t0fig.fintracker.model.dto;

import java.util.List;

public record BankCheckDTO(
    int imported,
    int duplicates,
    int zero,
    int categorised,
    List<BankCheckRowDTO> rows,
    List<BankSkippedRowDTO> skipped) {}
