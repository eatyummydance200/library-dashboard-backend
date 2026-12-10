package dev.library.schedule;

import static dev.library.common.Validation.*;

import dev.library.common.db.WriteLock;
import dev.library.common.exception.AppException;
import dev.library.schedule.ShiftSlipLine.Kind;
import dev.library.security.CurrentUser;
import dev.library.staff.Staff;
import dev.library.staff.StaffRepository;
import dev.library.user.UserRepository;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ShiftSlipService {
  private static final String INVALID = "전표 내용을 확인해주세요.";
  private final ShiftSlipRepository slips;
  private final ShiftSlipLineRepository lines;
  private final ShiftRepository shifts;
  private final StaffRepository staff;
  private final UserRepository users;
  private final WriteLock lock;

  public ShiftSlipService(ShiftSlipRepository slips, ShiftSlipLineRepository lines, ShiftRepository shifts,
      StaffRepository staff, UserRepository users, WriteLock lock) {
    this.slips = slips;
    this.lines = lines;
    this.shifts = shifts;
    this.staff = staff;
    this.users = users;
    this.lock = lock;
  }

  public List<ShiftSlipResponse> list(String week) {
    LocalDate start = monday(week == null ? today() : week);
    var found = slips.findByDayGreaterThanEqualAndDayLessThanOrderByDayAscIdAsc(start, start.plusDays(7));
    if (found.isEmpty()) return List.of();
    var bySlip = lines.findBySlipIdInOrderByIdAsc(found.stream().map(ShiftSlip::getId).toList()).stream()
        .collect(Collectors.groupingBy(line -> line.getSlip().getId()));
    return found.stream().map(slip -> ShiftSlipResponse.from(slip, bySlip.getOrDefault(slip.getId(), List.of())))
        .toList();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public ShiftSlipResponse create(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var applicant = applicant(body.get("applicant_id"));
    var items = lines(body.get("lines"));
    check(items, 0);
    var slip = new ShiftSlip();
    slip.setApplicant(applicant);
    slip.setCreatedBy(users.getReferenceById(actor.id()));
    return save(slip, items);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public ShiftSlipResponse update(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var slip = requested(id);
    var applicant = applicant(body.get("applicant_id"));
    var items = lines(body.get("lines"));
    check(items, id);
    lines.deleteAllInBatch(lines.findBySlipIdInOrderByIdAsc(List.of(id)));
    slip.setApplicant(applicant);
    return save(slip, items);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object delete(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    slips.delete(requested(id)); // lines: ON DELETE CASCADE
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public ShiftSlipResponse confirm(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var slip = find(id);
    if (slip.getConfirmedAt() != null) throw new AppException(409, "이미 확정된 전표입니다.");
    var items = lines.findBySlipIdInOrderByIdAsc(List.of(id));
    var current = check(items, id);
    for (var line : items) {
      switch (line.getKind()) {
        case CANCEL -> {
          shifts.delete(current.get(line.getShiftId()));
          line.setShiftId(null); // the DB would set NULL anyway (ON DELETE SET NULL)
        }
        case CHANGE -> {
          var shift = current.get(line.getShiftId());
          shift.setStart(line.getAfterStart());
          shift.setEnd(line.getAfterEnd());
          shift.setRole(line.getAfterRole());
        }
        case ADD -> {
          var shift = new Shift();
          shift.setStaff(line.getStaff());
          shift.setDay(line.getDay());
          shift.setStart(line.getAfterStart());
          shift.setEnd(line.getAfterEnd());
          shift.setRole(line.getAfterRole());
          shifts.save(shift);
          line.setShiftId(shift.getId());
        }
      }
    }
    slip.setConfirmedAt(Instant.now());
    slip.setConfirmedBy(users.getReferenceById(actor.id()));
    return ShiftSlipResponse.from(slip, items);
  }

  /**
   * Checks lines against the shifts of their days as they are now; used on save and on confirm.
   * Returns those days' shifts by id.
   */
  private Map<Long, Shift> check(List<ShiftSlipLine> items, long exclude) {
    var days = items.stream().map(ShiftSlipLine::getDay).collect(Collectors.toCollection(TreeSet::new));
    var current = new HashMap<Long, Shift>();
    for (var shift : shifts.findByDayGreaterThanEqualAndDayLessThanOrderByDayAscStartAscIdAsc(days.first(),
        days.last().plusDays(1)))
      if (days.contains(shift.getDay())) current.put(shift.getId(), shift);
    var touched = new HashSet<Long>();
    for (var line : items) {
      if (line.getKind() != Kind.CANCEL && !line.getStaff().isActive())
        fail(line.getStaff().getName() + "은(는) 재직 중인 근무자가 아닙니다.");
      if (line.getKind() == Kind.ADD) continue;
      if (line.getShiftId() != null && !touched.add(line.getShiftId())) fail("같은 근무가 전표에 두 번 들어 있습니다.");
      var shift = line.getShiftId() == null ? null : current.get(line.getShiftId());
      if (shift == null || !shift.getDay().equals(line.getDay())
          || !shift.getStaff().getId().equals(line.getStaff().getId())
          || shift.getStart() != line.getBeforeStart() || shift.getEnd() != line.getBeforeEnd()
          || shift.getRole() != line.getBeforeRole())
        throw new AppException(409, label(line) + " 근무가 지금 시간표와 다릅니다. 새로고침 후 다시 확인해주세요.");
    }
    if (!touched.isEmpty()) {
      var taken = new HashSet<>(lines.findRequestedShiftIds(touched, exclude));
      for (var line : items)
        if (line.getKind() != Kind.ADD && taken.contains(line.getShiftId()))
          throw new AppException(409, label(line) + " 근무는 요청 중인 다른 전표에 들어 있습니다.");
    }
    var blocks = new ArrayList<Block>();
    for (var shift : current.values())
      if (!touched.contains(shift.getId()))
        blocks.add(new Block(shift.getDay(), shift.getStaff(), shift.getStart(), shift.getEnd()));
    for (var line : items)
      if (line.getKind() != Kind.CANCEL)
        blocks.add(new Block(line.getDay(), line.getStaff(), line.getAfterStart(), line.getAfterEnd()));
    blocks.sort(Comparator.comparing(Block::day).thenComparing((Block block) -> block.staff().getId())
        .thenComparingInt(Block::start));
    for (int i = 1; i < blocks.size(); i++) {
      var previous = blocks.get(i - 1);
      var block = blocks.get(i);
      if (previous.day().equals(block.day()) && previous.staff().getId().equals(block.staff().getId())
          && previous.end() > block.start())
        throw new AppException(409, block.staff().getName() + "의 근무 시간이 겹칩니다.");
    }
    return current;
  }

  /** Parses 1~50 lines whose days are weekdays of one week (Mon~Sun). */
  private List<ShiftSlipLine> lines(Object raw) {
    if (!(raw instanceof List<?> list) || list.isEmpty() || list.size() > 50) throw invalid();
    var out = new ArrayList<ShiftSlipLine>();
    LocalDate week = null;
    for (Object value : list) {
      if (!(value instanceof Map<?, ?> fields)) throw invalid();
      LocalDate day = day(fields.get("day"));
      if (day.getDayOfWeek().getValue() > 5) fail("평일 날짜를 선택해주세요.");
      if (week == null) week = day.with(DayOfWeek.MONDAY);
      else if (!week.equals(day.with(DayOfWeek.MONDAY))) throw invalid();
      var kind = Arrays.stream(Kind.values()).filter(k -> k.apiValue().equals(fields.get("kind"))).findFirst()
          .orElseThrow(ShiftSlipService::invalid);
      Object shiftId = fields.get("shift_id");
      Span before = span(fields.get("before")), after = span(fields.get("after"));
      if ((kind == Kind.ADD) != (shiftId == null) || (kind == Kind.ADD) != (before == null)
          || (kind == Kind.CANCEL) != (after == null) || (kind == Kind.CHANGE && before.equals(after)))
        throw invalid();
      var line = new ShiftSlipLine();
      line.setDay(day);
      line.setKind(kind);
      line.setShiftId(shiftId == null ? null : positive(shiftId));
      line.setStaff(staff.findById(positive(fields.get("staff_id")))
          .orElseThrow(() -> new AppException(400, "근무자를 찾을 수 없습니다.")));
      if (before != null) line.setBefore(before.start(), before.end(), before.role());
      if (after != null) line.setAfter(after.start(), after.end(), after.role());
      out.add(line);
    }
    return out;
  }

  /** Saves the slip with its new lines; the slip day is the earliest line day. */
  private ShiftSlipResponse save(ShiftSlip slip, List<ShiftSlipLine> items) {
    slip.setDay(items.stream().map(ShiftSlipLine::getDay).min(Comparator.naturalOrder()).orElseThrow());
    slip.setIssuedAt(Instant.now());
    slips.save(slip);
    items.forEach(line -> line.setSlip(slip));
    lines.saveAll(items);
    return ShiftSlipResponse.from(slip, items);
  }

  private Staff applicant(Object value) {
    if (!integer(value)) fail("재직 중인 신청인을 선택해주세요.");
    return staff.findById(((Number) value).longValue()).filter(Staff::isActive)
        .orElseThrow(() -> new AppException(400, "재직 중인 신청인을 선택해주세요."));
  }

  private ShiftSlip find(long id) {
    return slips.findById(id).orElseThrow(() -> new AppException(404, "전표를 찾을 수 없습니다."));
  }

  private ShiftSlip requested(long id) {
    var slip = find(id);
    if (slip.getConfirmedAt() != null) throw new AppException(409, "확정된 전표는 바꿀 수 없습니다.");
    return slip;
  }

  private static Span span(Object value) {
    if (value == null) return null;
    if (!(value instanceof Map<?, ?> time) || !integer(time.get("start")) || !integer(time.get("end"))) throw invalid();
    long start = ((Number) time.get("start")).longValue(), end = ((Number) time.get("end")).longValue();
    return new Span((int) start, (int) end, ScheduleService.time(start, end, time.get("role")));
  }

  private static long positive(Object value) {
    if (!integer(value) || ((Number) value).longValue() < 1) throw invalid();
    return ((Number) value).longValue();
  }

  private static String label(ShiftSlipLine line) {
    return line.getStaff().getName() + " " + clock(line.getBeforeStart()) + "–" + clock(line.getBeforeEnd());
  }

  private static String clock(int minutes) {
    return String.format("%02d:%02d", minutes / 60, minutes % 60);
  }

  private static AppException invalid() {
    return new AppException(400, INVALID);
  }

  private record Span(int start, int end, ShiftRole role) {}

  private record Block(LocalDate day, Staff staff, int start, int end) {}
}
