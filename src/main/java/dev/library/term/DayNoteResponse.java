package dev.library.term;
import java.time.LocalDate;
public record DayNoteResponse(LocalDate day, String text) {
  public static DayNoteResponse from(DayNote note) {
    return new DayNoteResponse(note.getDay(), note.getText());
  }
}
