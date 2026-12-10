package dev.library.schedule;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ShiftSlipResponse(Long id, LocalDate day, @JsonProperty("applicant_id") Long applicantId, String status,
    @JsonProperty("issued_at") Instant issuedAt, @JsonProperty("confirmed_at") Instant confirmedAt, List<Line> lines) {

  public record Time(int start, int end, String role) {
    static Time of(Integer start, Integer end, ShiftRole role) {
      return start == null ? null : new Time(start, end, role.apiValue());
    }
  }

  public record Line(LocalDate day, String kind, @JsonProperty("shift_id") Long shiftId, @JsonProperty("staff_id") Long staffId,
      Time before, Time after) {}

  static ShiftSlipResponse from(ShiftSlip slip, List<ShiftSlipLine> lines) {
    return new ShiftSlipResponse(slip.getId(), slip.getDay(), slip.getApplicant().getId(),
        slip.getConfirmedAt() == null ? "requested" : "confirmed", slip.getIssuedAt(), slip.getConfirmedAt(),
        lines.stream().map(line -> new Line(line.getDay(), line.getKind().apiValue(), line.getShiftId(), line.getStaff().getId(),
            Time.of(line.getBeforeStart(), line.getBeforeEnd(), line.getBeforeRole()),
            Time.of(line.getAfterStart(), line.getAfterEnd(), line.getAfterRole()))).toList());
  }
}
