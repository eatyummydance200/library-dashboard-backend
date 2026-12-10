package dev.library.schedule;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftSlipRepository extends JpaRepository<ShiftSlip, Long> {
  List<ShiftSlip> findByDayGreaterThanEqualAndDayLessThanOrderByDayAscIdAsc(LocalDate start, LocalDate end);
}
