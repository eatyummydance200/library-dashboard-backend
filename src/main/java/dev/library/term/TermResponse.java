package dev.library.term;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
public record TermResponse(Long id, String name, String kind,
    @JsonProperty("start_date") LocalDate startDate, @JsonProperty("end_date") LocalDate endDate,
    @JsonProperty("national_end_date") LocalDate nationalEndDate,
    @JsonProperty("display_start") int displayStart, @JsonProperty("display_end") int displayEnd) {
  public static TermResponse from(WorkTerm term) {
    return new TermResponse(term.getId(), term.getName(), term.getKind().apiValue(), term.getStartDate(),
        term.getEndDate(), term.getNationalEndDate(), term.getDisplayStart(), term.getDisplayEnd());
  }
}
