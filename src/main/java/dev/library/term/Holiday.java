package dev.library.term;

import jakarta.persistence.*;
import java.time.LocalDate;

/** 공휴일·휴관일. 기간과 무관한 전역 목록이며 날짜당 하나다. */
@Entity
@Table(name = "holidays", uniqueConstraints = {@UniqueConstraint(columnNames = {"day"})})
public class Holiday {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "day", nullable = false)
  private LocalDate day;

  @Column(name = "name", length = 40, nullable = false)
  private String name;

  protected Holiday() {}

  public Long getId() {
    return id;
  }

  public LocalDate getDay() {
    return day;
  }

  public void setDay(LocalDate day) {
    this.day = day;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }
}
