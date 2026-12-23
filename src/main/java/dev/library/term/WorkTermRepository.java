package dev.library.term;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface WorkTermRepository extends JpaRepository<WorkTerm, Long> {
  List<WorkTerm> findAllByOrderByStartDateAsc();

  /** [start, end]와 하루라도 겹치는 다른 기간이 있는지. */
  @Query("select count(t) > 0 from WorkTerm t where t.startDate <= :end and t.endDate >= :start and t.id <> :exclude")
  boolean overlapping(LocalDate start, LocalDate end, Long exclude);

  /** 그날이 속한 기간. 기간은 겹치지 않으므로 최대 하나다. */
  Optional<WorkTerm> findFirstByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate day, LocalDate sameDay);

  /** [from, to]와 겹치는 기간. 인자 순서는 (to, from)이다. */
  List<WorkTerm> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(LocalDate to, LocalDate from);
}
