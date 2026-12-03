package me.t0fig.fintracker.model.dto;

import java.util.List;

public record BankPreviewDTO(
    List<BankLineDTO> lines,
    List<String> columns,
    List<List<String>> rows,
    int total,
    BankMappingDTO guess,
    boolean saved) {}
