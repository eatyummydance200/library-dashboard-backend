package dev.library.term;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {
  List<Holiday> findAllByOrderByDayAsc();

  Optional<Holiday> findByDay(LocalDate day);

  /** 양끝 포함. */
  List<Holiday> findByDayBetweenOrderByDayAsc(LocalDate from, LocalDate to);

  boolean existsByDayAndIdNot(LocalDate day, Long id);
}
