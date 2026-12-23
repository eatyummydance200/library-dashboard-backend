package dev.library.schedule;

import dev.library.common.Validation;

import static dev.library.common.Validation.*;
import dev.library.common.db.WriteLock;
import dev.library.common.exception.AppException;
import dev.library.security.CurrentUser;
import dev.library.staff.Staff;
import dev.library.staff.StaffRepository;
import dev.library.staff.StaffResponse;
import dev.library.staff.WorkType;
import dev.library.term.TermService;
import dev.library.user.UserRepository;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ScheduleService {
  private final ShiftRepository shifts;
  private final ConfirmedShiftRepository confirmed;
  private final StaffHourOverrideRepository hours;
  private final StaffRepository staff;
  private final UserRepository users;
  private final TermService terms;
  private final WriteLock lock;

  public ScheduleService(ShiftRepository shifts, ConfirmedShiftRepository confirmed,
      StaffHourOverrideRepository hours, StaffRepository staff, UserRepository users, TermService terms,
      WriteLock lock) {
    this.shifts = shifts;
    this.confirmed = confirmed;
    this.hours = hours;
    this.staff = staff;
    this.users = users;
    this.terms = terms;
    this.lock = lock;
  }

  private LocalDate week(String value) {
    return monday(value == null ? today() : value);
  }

  private List<Shift> shifts(LocalDate start, LocalDate end) {
    return shifts.findByDayGreaterThanEqualAndDayLessThanOrderByDayAscStartAscIdAsc(start, end);
  }

  public Object schedule(String week, String from, String to) {
    var people = staff.findAllByOrderByIdAsc().stream().map(StaffResponse::from).toList();
    if (from != null || to != null) {
      // 기간 조회(양끝 포함). 있으면 week는 무시한다.
      LocalDate first = rangeDay(from), last = rangeDay(to);
      if (last.isBefore(first) || ChronoUnit.DAYS.between(first, last) + 1 > 366) fail("조회 기간을 확인해주세요.");
      return Map.of("from", first, "to", last, "staff", people,
          "shifts", shifts(first, last.plusDays(1)).stream().map(ShiftResponse::from).toList(),
          "holidays", terms.holidays(first, last), "notes", terms.notes(first, last));
    }
    LocalDate start = week(week);
    return Map.of("week", start, "staff", people,
        "shifts", shifts(start, start.plusDays(7)).stream().map(ShiftResponse::from).toList(),
        "holidays", terms.holidays(start, start.plusDays(6)), "notes", terms.notes(start, start.plusDays(6)));
  }

  private static LocalDate rangeDay(String value) {
    if (value == null) fail("조회 기간을 확인해주세요.");
    try {
      return day(value);
    } catch (AppException e) {
      throw new AppException(400, "조회 기간을 확인해주세요.");
    }
  }

  public Object originalSchedule() {
    var entries = confirmed.findAllByOrderByWeekdayAscStartAscIdAsc();
    return Map.of("saved", !entries.isEmpty(),
        "staff", staff.findAllByOrderByIdAsc().stream().map(StaffResponse::from).toList(),
        "shifts", entries.stream().map(ConfirmedShiftResponse::from).toList());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveOriginalSchedule(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    if (!(body.get("shifts") instanceof List<?> raw) || raw.size() > 10000)
      throw new AppException(400, "확정 근무 목록을 확인해주세요.");
    lock.acquire();
    var entries = new ArrayList<ConfirmedShift>();
    for (Object value : raw) {
      if (!(value instanceof Map<?, ?> fields)) throw new AppException(400, "확정 근무 목록을 확인해주세요.");
      Object weekday = fields.get("weekday");
      if (!integer(weekday) || ((Number) weekday).longValue() < 1 || ((Number) weekday).longValue() > 5)
        fail("확정 근무는 월요일부터 금요일까지만 저장할 수 있습니다.");
      var values = new HashMap<String, Object>();
      for (String key : List.of("staff_id", "start", "end", "role")) values.put(key, fields.get(key));
      // Retired staff may stay in the confirmed table; copying skips them.
      var input = input(values, false);
      var shift = new ConfirmedShift();
      shift.setStaff(input.staff());
      shift.setWeekday(number(weekday));
      shift.setStart(input.start());
      shift.setEnd(input.end());
      shift.setRole(input.role());
      entries.add(shift);
    }
    var sorted = entries.stream().sorted(Comparator.comparingInt(ConfirmedShift::getWeekday)
        .thenComparing(shift -> shift.getStaff().getId()).thenComparingInt(ConfirmedShift::getStart)).toList();
    for (int i = 1; i < sorted.size(); i++) {
      var previous = sorted.get(i - 1);
      var current = sorted.get(i);
      if (previous.getWeekday() == current.getWeekday() && previous.getStaff().getId().equals(current.getStaff().getId())
          && previous.getEnd() > current.getStart()) throw new AppException(409, "같은 사람의 확정 근무 시간이 겹칩니다.");
    }
    confirmed.deleteAllInBatch();
    confirmed.saveAll(entries);
    return ok();
  }

  public Object weeklyHours() {
    return Map.of("overrides", hours.findAllByOrderByStaffIdAsc().stream().map(StaffHoursResponse::from).toList());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveWeeklyHours(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    int total = boundedInteger(body.get("total_minutes"), "총 근무 시간", 3900);
    int desk = boundedInteger(body.get("desk_minutes"), "데스크 시간", 3900);
    int opens = boundedInteger(body.get("opens"), "오픈 횟수", 5);
    int closes = boundedInteger(body.get("closes"), "마감 횟수", 5);
    if (total % 30 != 0 || desk % 30 != 0 || desk > total)
      fail("시간은 30분 단위이며 데스크 시간은 총 근무 시간을 초과할 수 없습니다.");
    lock.acquire();
    var person = staff.findById(id).orElseThrow(() -> new AppException(404, "근무자를 찾을 수 없습니다."));
    var value = hours.findByStaffId(id).orElseGet(StaffHourOverride::new);
    value.setStaff(person);
    value.setTotalMinutes(total);
    value.setDeskMinutes(desk);
    value.setOpens(opens);
    value.setCloses(closes);
    value.setUpdatedBy(users.getReferenceById(actor.id()));
    value.setUpdatedAt(Instant.now());
    hours.save(value);
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object resetWeeklyHours(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    hours.findByStaffId(id).ifPresent(hours::delete);
    return ok();
  }

  public Object workHours() {
    LocalDate today = LocalDate.now(KOREA);
    // 미지정 기간이 가장 넓으니 한 번 읽고 사람별 종료일로 자른다
    var widest = WorkType.term(null, today);
    var days = new HashMap<Long, List<WorkHoursResponse.Day>>();
    for (Object[] row : shifts.dailyMinutes(widest.start(), widest.end()))
      days.computeIfAbsent((Long) row[0], key -> new ArrayList<>())
          .add(new WorkHoursResponse.Day((LocalDate) row[1], ((Number) row[2]).intValue()));
    return Map.of("staff", staff.findByActiveTrueOrderByIdAsc().stream().map(person -> {
      var term = WorkType.term(person.getWorkType(), today);
      return new WorkHoursResponse(person.getId(), person.getName(), WorkType.apiValue(person.getWorkType()),
          term.start(), term.end(), person.getPriorMinutes(),
          days.getOrDefault(person.getId(), List.of()).stream().filter(d -> !d.day().isAfter(term.end())).toList());
    }).toList());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object savePriorMinutes(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    Object value = body.get("prior_minutes");
    if (!integer(value) || ((Number) value).longValue() < 0 || ((Number) value).longValue() > 30000
        || ((Number) value).longValue() % 30 != 0) fail("조정 시간은 0~500시간 사이의 30분 단위입니다.");
    lock.acquire();
    var person = staff.findById(id).orElseThrow(() -> new AppException(404, "근무자를 찾을 수 없습니다."));
    person.setPriorMinutes(number(value));
    return ok();
  }

  private ShiftInput input(Map<String, Object> body, boolean active) {
    if (!integer(body.get("staff_id")) || !integer(body.get("start")) || !integer(body.get("end")))
      fail("근무자와 시간을 확인해주세요.");
    long staffId = id(body.get("staff_id"), "근무자");
    long start = ((Number) body.get("start")).longValue(), end = ((Number) body.get("end")).longValue();
    Object role = body.get("role");
    if (start < 540 || end > 1320 || start >= end || start % 30 != 0 || end % 30 != 0
        || role == null || !List.of("desk", "general").contains(role))
      fail("근무 시간은 09:00~22:00 사이의 30분 단위입니다.");
    var person = staff.findById(staffId).filter(found -> !active || found.isActive())
        .orElseThrow(() -> new AppException(400, active ? "재직 중인 근무자를 선택해주세요." : "근무자를 찾을 수 없습니다."));
    return new ShiftInput(person, (int) start, (int) end, ShiftRole.valueOf(((String) role).toUpperCase(Locale.ROOT)));
  }

  private void apply(Shift shift, Map<String, Object> body, long exclude) {
    LocalDate day = day(body.get("day"));
    if (day.getDayOfWeek().getValue() > 5) fail("평일 날짜를 선택해주세요.");
    var input = input(body, true);
    terms.checkShiftDay(day, input.staff());
    if (shifts.overlaps(day, input.staff().getId(), input.start(), input.end(), exclude))
      throw new AppException(409, "같은 사람의 근무 시간이 겹칩니다.");
    shift.setStaff(input.staff());
    shift.setDay(day);
    shift.setStart(input.start());
    shift.setEnd(input.end());
    shift.setRole(input.role());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object addShift(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var shift = new Shift();
    apply(shift, body, 0);
    shifts.save(shift);
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveShift(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var shift = shifts.findById(id).orElseThrow(() -> new AppException(404, "근무를 찾을 수 없습니다."));
    apply(shift, body, id);
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object deleteShift(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    shifts.findById(id).ifPresent(shifts::delete);
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object copy(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    LocalDate target = monday(text(body.get("target"), "날짜", 10, true));
    boolean overwrite = Boolean.TRUE.equals(body.get("overwrite"));
    lock.acquire();
    var entries = confirmed.findAllByOrderByWeekdayAscStartAscIdAsc();
    if (entries.isEmpty()) throw new AppException(409, "확정된 근무 시간표를 먼저 저장해주세요.");
    var existing = shifts(target, target.plusDays(7));
    if (!existing.isEmpty()) {
      if (!overwrite) return Map.of("ok", false, "existing", existing.size());
      shifts.deleteAllInBatch(existing);
    }
    // 휴일과 국가근로 종료 후 날짜는 막지 않고 건너뛴 수를 알려준다.
    var rules = terms.rules(target, target.plusDays(6));
    int count = 0, skipped = 0, holidaySkipped = 0, nationalSkipped = 0;
    for (var entry : entries) {
      if (!entry.getStaff().isActive()) {
        skipped++;
        continue;
      }
      LocalDate day = target.plusDays(entry.getWeekday() - 1);
      if (rules.holiday(day) != null) {
        holidaySkipped++;
        continue;
      }
      if (rules.nationalEnded(day, entry.getStaff())) {
        nationalSkipped++;
        continue;
      }
      var shift = new Shift();
      shift.setStaff(entry.getStaff());
      shift.setDay(day);
      shift.setStart(entry.getStart());
      shift.setEnd(entry.getEnd());
      shift.setRole(entry.getRole());
      shifts.save(shift);
      count++;
    }
    return Map.of("ok", true, "count", count, "skipped", skipped,
        "holiday_skipped", holidaySkipped, "national_skipped", nationalSkipped);
  }

  private List<ShiftResponse> active(List<Shift> entries, ZonedDateTime at) {
    if (at == null) return List.of();
    return entries.stream().filter(shift -> {
      var start = shift.getDay().atStartOfDay(KOREA);
      return !at.isBefore(start.plusMinutes(shift.getStart())) && at.isBefore(start.plusMinutes(shift.getEnd()));
    }).map(ShiftResponse::from).toList();
  }

  public Object status(String at) {
    ZonedDateTime moment;
    try {
      moment = at == null ? ZonedDateTime.now(KOREA) : ZonedDateTime.parse(at).withZoneSameInstant(KOREA);
    } catch (Exception e) {
      try {
        moment = LocalDateTime.parse(at).atZone(KOREA);
      } catch (Exception bad) {
        throw new AppException(400, "기준 시각을 확인해주세요.");
      }
    }
    var entries = shifts(moment.toLocalDate().minusDays(7), moment.toLocalDate().plusDays(8));
    var boundaries = new TreeSet<ZonedDateTime>();
    for (var shift : entries) {
      var start = shift.getDay().atStartOfDay(KOREA);
      boundaries.add(start.plusMinutes(shift.getStart()));
      boundaries.add(start.plusMinutes(shift.getEnd()));
    }
    var previous = boundaries.floor(moment);
    var next = boundaries.higher(moment);
    var previousAt = previous == null ? null : previous.minusNanos(1000);
    if (active(entries, moment).isEmpty() && previousAt != null && active(entries, previousAt).isEmpty()) {
      previousAt = null;
      for (var shift : entries) {
        var end = shift.getDay().atStartOfDay(KOREA).plusMinutes(shift.getEnd());
        if (!end.isAfter(moment) && (previousAt == null || end.isAfter(previousAt)))
          previousAt = end.minusNanos(1000);
      }
    }
    var out = new LinkedHashMap<String, Object>();
    out.put("at", moment.toOffsetDateTime().toString());
    out.put("previous", active(entries, previousAt));
    out.put("current", active(entries, moment));
    out.put("next", active(entries, next));
    out.put("previous_at", previous == null ? null : previous.toOffsetDateTime().toString());
    out.put("next_at", next == null ? null : next.toOffsetDateTime().toString());
    return out;
  }

  private static int boundedInteger(Object value, String label, int maximum) {
    if (!integer(value) || ((Number) value).longValue() < 0 || ((Number) value).longValue() > maximum)
      throw new AppException(400, label + "을(를) 확인해주세요.");
    return number(value);
  }

  private record ShiftInput(Staff staff, int start, int end, ShiftRole role) {}
}
