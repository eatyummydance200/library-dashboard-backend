package dev.library.term;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DayNoteRepository extends JpaRepository<DayNote, Long> {
  Optional<DayNote> findByDay(LocalDate day);

  /** 양끝 포함. */
  List<DayNote> findByDayBetweenOrderByDayAsc(LocalDate from, LocalDate to);
}
