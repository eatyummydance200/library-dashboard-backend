package dev.library.schedule;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ShiftSlipLineRepository extends JpaRepository<ShiftSlipLine, Long> {
  List<ShiftSlipLine> findBySlipIdInOrderByIdAsc(Collection<Long> slipIds);

  /** Shift ids already used by requested (unconfirmed) slips other than {@code exclude}. */
  @Query("select l.shiftId from ShiftSlipLine l where l.shiftId in :ids and l.slip.confirmedAt is null and l.slip.id <> :exclude")
  List<Long> findRequestedShiftIds(Collection<Long> ids, Long exclude);
}
