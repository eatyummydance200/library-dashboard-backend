package dev.library.term;

import jakarta.persistence.*;
import java.time.LocalDate;

/** 학기·방학 기간(양끝 포함). 기간끼리 날짜가 겹치지 않는다. */
@Entity
@Table(name = "work_terms")
public class WorkTerm {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "name", length = 40, nullable = false)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(name = "kind", length = 16, nullable = false)
  private TermKind kind;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  /** 이 날까지 국가근로 학생을 배정할 수 있다. null이면 제한 없음. */
  @Column(name = "national_end_date")
  private LocalDate nationalEndDate;

  @Column(name = "display_start", nullable = false)
  private int displayStart;

  @Column(name = "display_end", nullable = false)
  private int displayEnd;

  protected WorkTerm() {}

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public TermKind getKind() {
    return kind;
  }

  public void setKind(TermKind kind) {
    this.kind = kind;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public void setStartDate(LocalDate startDate) {
    this.startDate = startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public void setEndDate(LocalDate endDate) {
    this.endDate = endDate;
  }

  public LocalDate getNationalEndDate() {
    return nationalEndDate;
  }

  public void setNationalEndDate(LocalDate nationalEndDate) {
    this.nationalEndDate = nationalEndDate;
  }

  public int getDisplayStart() {
    return displayStart;
  }

  public void setDisplayStart(int displayStart) {
    this.displayStart = displayStart;
  }

  public int getDisplayEnd() {
    return displayEnd;
  }

  public void setDisplayEnd(int displayEnd) {
    this.displayEnd = displayEnd;
  }
}
