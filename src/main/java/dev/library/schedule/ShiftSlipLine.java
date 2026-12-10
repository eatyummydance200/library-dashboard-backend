package dev.library.schedule;

import dev.library.staff.Staff;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Table(name = "shift_slip_lines")
public class ShiftSlipLine {
  public enum Kind {
    CANCEL, ADD, CHANGE;

    public String apiValue() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "slip_id", nullable = false)
  private ShiftSlip slip;

  @Column(name = "day", nullable = false)
  private LocalDate day;

  @Enumerated(EnumType.STRING)
  @Column(name = "kind", length = 16, nullable = false)
  private Kind kind;

  // Plain column, not an association: the DB sets it to NULL when the shift is deleted.
  @Column(name = "shift_id")
  private Long shiftId;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "staff_id", nullable = false)
  private Staff staff;

  @Column(name = "before_start")
  private Integer beforeStart;

  @Column(name = "before_end")
  private Integer beforeEnd;

  @Enumerated(EnumType.STRING)
  @Column(name = "before_role", length = 16)
  private ShiftRole beforeRole;

  @Column(name = "after_start")
  private Integer afterStart;

  @Column(name = "after_end")
  private Integer afterEnd;

  @Enumerated(EnumType.STRING)
  @Column(name = "after_role", length = 16)
  private ShiftRole afterRole;

  protected ShiftSlipLine() {}

  public Long getId() {
    return id;
  }

  public ShiftSlip getSlip() {
    return slip;
  }

  public void setSlip(ShiftSlip slip) {
    this.slip = slip;
  }

  public LocalDate getDay() {
    return day;
  }

  public void setDay(LocalDate day) {
    this.day = day;
  }

  public Kind getKind() {
    return kind;
  }

  public void setKind(Kind kind) {
    this.kind = kind;
  }

  public Long getShiftId() {
    return shiftId;
  }

  public void setShiftId(Long shiftId) {
    this.shiftId = shiftId;
  }

  public Staff getStaff() {
    return staff;
  }

  public void setStaff(Staff staff) {
    this.staff = staff;
  }

  public Integer getBeforeStart() {
    return beforeStart;
  }

  public Integer getBeforeEnd() {
    return beforeEnd;
  }

  public ShiftRole getBeforeRole() {
    return beforeRole;
  }

  public void setBefore(Integer start, Integer end, ShiftRole role) {
    this.beforeStart = start;
    this.beforeEnd = end;
    this.beforeRole = role;
  }

  public Integer getAfterStart() {
    return afterStart;
  }

  public Integer getAfterEnd() {
    return afterEnd;
  }

  public ShiftRole getAfterRole() {
    return afterRole;
  }

  public void setAfter(Integer start, Integer end, ShiftRole role) {
    this.afterStart = start;
    this.afterEnd = end;
    this.afterRole = role;
  }
}
