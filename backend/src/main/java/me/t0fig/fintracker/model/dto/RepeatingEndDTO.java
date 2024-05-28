package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record RepeatingEndDTO(@JsonProperty("ending_type") String type,
                              @JsonProperty("ending_date") @JsonFormat(pattern = "dd.MM.yyyy") LocalDate date, Integer count) {

}
