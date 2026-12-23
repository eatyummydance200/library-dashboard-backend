package dev.library.term;

import static dev.library.common.Validation.*;
import dev.library.common.db.WriteLock;
import dev.library.common.exception.AppException;
import dev.library.schedule.ShiftRepository;
import dev.library.security.CurrentUser;
import dev.library.staff.Staff;
import dev.library.staff.WorkType;
import dev.library.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class TermService {
  private final WorkTermRepository terms;
  private final HolidayRepository holidays;
  private final DayNoteRepository notes;
  private final ShiftRepository shifts;
  private final UserRepository users;
  private final WriteLock lock;

  public TermService(WorkTermRepository terms, HolidayRepository holidays, DayNoteRepository notes,
      ShiftRepository shifts, UserRepository users, WriteLock lock) {
    this.terms = terms;
    this.holidays = holidays;
    this.notes = notes;
    this.shifts = shifts;
    this.users = users;
    this.lock = lock;
  }

  public Object terms() {
    return Map.of("terms", terms.findAllByOrderByStartDateAsc().stream().map(TermResponse::from).toList());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object addTerm(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    var term = new WorkTerm();
    apply(term, body);
    lock.acquire();
    if (terms.overlapping(term.getStartDate(), term.getEndDate(), 0L))
      throw new AppException(409, "다른 기간과 날짜가 겹칩니다.");
    terms.save(term);
    return Map.of("ok", true, "id", term.getId());
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveTerm(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    var term = terms.findById(id).orElseThrow(() -> new AppException(404, "기간을 찾을 수 없습니다."));
    apply(term, body);
    if (terms.overlapping(term.getStartDate(), term.getEndDate(), id))
      throw new AppException(409, "다른 기간과 날짜가 겹칩니다.");
    return ok();
  }

  /** 기간만 지운다. 그 기간의 근무는 그대로 둔다. */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object deleteTerm(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    terms.findById(id).ifPresent(terms::delete);
    return ok();
  }

  public Object holidays() {
    return Map.of("holidays", holidays.findAllByOrderByDayAsc().stream().map(HolidayResponse::from).toList());
  }

  /** 양끝 포함. 시간표 조회 응답용. */
  public List<HolidayResponse> holidays(LocalDate from, LocalDate to) {
    return holidays.findByDayBetweenOrderByDayAsc(from, to).stream().map(HolidayResponse::from).toList();
  }

  // 이미 근무가 있는 날도 휴일로 등록할 수 있다. 그날 근무 수(shift_count)를 돌려줘 화면에서 알린다.
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object addHoliday(Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    LocalDate day = day(body.get("day"));
    String name = text(body.get("name"), "휴일 이름", 40, true);
    lock.acquire();
    if (holidays.existsByDayAndIdNot(day, 0L)) throw new AppException(409, "이미 휴일로 등록된 날짜입니다.");
    var holiday = new Holiday();
    holiday.setDay(day);
    holiday.setName(name);
    holidays.save(holiday);
    return Map.of("ok", true, "id", holiday.getId(), "shift_count", shifts.countByDay(day));
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveHoliday(long id, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    LocalDate day = day(body.get("day"));
    String name = text(body.get("name"), "휴일 이름", 40, true);
    lock.acquire();
    var holiday = holidays.findById(id).orElseThrow(() -> new AppException(404, "휴일을 찾을 수 없습니다."));
    if (holidays.existsByDayAndIdNot(day, id)) throw new AppException(409, "이미 휴일로 등록된 날짜입니다.");
    holiday.setDay(day);
    holiday.setName(name);
    return Map.of("ok", true, "shift_count", shifts.countByDay(day));
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object deleteHoliday(long id, CurrentUser actor) {
    actor.requireAdmin();
    lock.acquire();
    holidays.findById(id).ifPresent(holidays::delete);
    return ok();
  }

  /** 양끝 포함. 시간표 조회 응답용. */
  public List<DayNoteResponse> notes(LocalDate from, LocalDate to) {
    return notes.findByDayBetweenOrderByDayAsc(from, to).stream().map(DayNoteResponse::from).toList();
  }

  /** 날짜 일정 저장. 하루 하나라 있으면 덮어쓴다. */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object saveNote(String value, Map<String, Object> body, CurrentUser actor) {
    actor.requireAdmin();
    LocalDate day = day(value);
    String text = body.get("text") instanceof String s ? s.strip() : "";
    if (text.isEmpty()) fail("일정을 입력해주세요.");
    if (text.codePointCount(0, text.length()) > 20) fail("일정은 20자 이하로 입력해주세요.");
    lock.acquire();
    var note = notes.findByDay(day).orElseGet(() -> new DayNote(day));
    note.setText(text);
    note.setUpdatedBy(users.getReferenceById(actor.id()));
    note.setUpdatedAt(Instant.now());
    notes.save(note);
    return ok();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object deleteNote(String value, CurrentUser actor) {
    actor.requireAdmin();
    LocalDate day = day(value);
    lock.acquire();
    notes.findByDay(day).ifPresent(notes::delete);
    return ok();
  }

  /**
   * 근무를 넣거나 옮길 날짜 검사. 휴일이면 400, 그날이 속한 기간의 국가근로 종료일 다음 날부터
   * 국가근로 학생이면 400. 근무 쓰기 트랜잭션 안에서 부른다.
   */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void checkShiftDay(LocalDate day, Staff staff) {
    var rules = rules(day, day);
    String holiday = rules.holiday(day);
    if (holiday != null) fail("휴일(" + holiday + ")에는 근무를 넣을 수 없습니다.");
    LocalDate nationalEnd = rules.nationalEnd(day);
    if (nationalEnd != null && staff.getWorkType() == WorkType.NATIONAL)
      fail("국가근로 종료일(" + nationalEnd + ") 이후에는 국가근로 학생을 배정할 수 없습니다.");
  }

  /** [from, to] 안의 휴일과 기간을 한 번에 읽는다. 확정표 복사처럼 여러 날짜를 검사할 때 쓴다. */
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public DayRules rules(LocalDate from, LocalDate to) {
    var names = new HashMap<LocalDate, String>();
    for (var holiday : holidays.findByDayBetweenOrderByDayAsc(from, to)) names.put(holiday.getDay(), holiday.getName());
    return new DayRules(names, terms.findByStartDateLessThanEqualAndEndDateGreaterThanEqual(to, from));
  }

  public record DayRules(Map<LocalDate, String> holidays, List<WorkTerm> terms) {
    /** 휴일 이름, 휴일이 아니면 null. */
    public String holiday(LocalDate day) {
      return holidays.get(day);
    }

    /** 그날이 국가근로 종료일 다음 날 이후면 그 종료일, 아니면 null. */
    public LocalDate nationalEnd(LocalDate day) {
      for (var term : terms) {
        if (day.isBefore(term.getStartDate()) || day.isAfter(term.getEndDate())) continue;
        var end = term.getNationalEndDate();
        return end != null && day.isAfter(end) ? end : null;
      }
      return null;
    }

    public boolean nationalEnded(LocalDate day, Staff staff) {
      return staff.getWorkType() == WorkType.NATIONAL && nationalEnd(day) != null;
    }
  }

  private void apply(WorkTerm term, Map<String, Object> body) {
    String name = text(body.get("name"), "기간 이름", 40, true);
    var kind = TermKind.parse(body.get("kind"));
    LocalDate start = day(body.get("start_date")), end = day(body.get("end_date"));
    if (end.isBefore(start)) fail("종료일은 시작일과 같거나 이후여야 합니다.");
    if (ChronoUnit.DAYS.between(start, end) + 1 > 366) fail("기간은 1년을 넘을 수 없습니다.");
    LocalDate nationalEnd = body.get("national_end_date") == null ? null : day(body.get("national_end_date"));
    if (nationalEnd != null && (nationalEnd.isBefore(start) || nationalEnd.isAfter(end)))
      fail("국가근로 종료일은 기간 안의 날짜여야 합니다.");
    int displayStart = display(body.get("display_start"), kind.displayStart());
    int displayEnd = display(body.get("display_end"), kind.displayEnd());
    if (displayEnd <= displayStart) fail("표시 시간은 09:00~22:00 사이의 30분 단위입니다.");
    term.setName(name);
    term.setKind(kind);
    term.setStartDate(start);
    term.setEndDate(end);
    term.setNationalEndDate(nationalEnd);
    term.setDisplayStart(displayStart);
    term.setDisplayEnd(displayEnd);
  }

  /** 생략·null이면 종류별 기본값. */
  private static int display(Object value, int fallback) {
    if (value == null) return fallback;
    if (!integer(value) || ((Number) value).longValue() < 540 || ((Number) value).longValue() > 1320
        || ((Number) value).longValue() % 30 != 0) fail("표시 시간은 09:00~22:00 사이의 30분 단위입니다.");
    return number(value);
  }
}
