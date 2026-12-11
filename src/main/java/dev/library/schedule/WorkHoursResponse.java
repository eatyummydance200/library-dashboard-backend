package dev.library.schedule;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
public record WorkHoursResponse(@JsonProperty("staff_id") Long staffId, String name, @JsonProperty("work_type") String workType,
    @JsonProperty("period_start") LocalDate periodStart, @JsonProperty("period_end") LocalDate periodEnd,
    @JsonProperty("prior_minutes") int priorMinutes, List<Day> days) {
  public record Day(LocalDate day, int minutes) {}
}
