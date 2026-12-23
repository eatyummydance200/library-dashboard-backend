package dev.library.term;
import java.time.LocalDate;
public record HolidayResponse(Long id, LocalDate day, String name) {
  public static HolidayResponse from(Holiday holiday) {
    return new HolidayResponse(holiday.getId(), holiday.getDay(), holiday.getName());
  }
}
