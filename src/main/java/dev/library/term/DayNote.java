package dev.library.term;

import dev.library.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** 날짜 일정(관리자 메모). 날짜당 하나, 20자 이하. */
@Entity
@Table(name = "day_notes", uniqueConstraints = {@UniqueConstraint(columnNames = {"day"})})
public class DayNote {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "day", nullable = false)
  private LocalDate day;

  @Column(name = "text", length = 40, nullable = false)
  private String text;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "updated_by", nullable = false)
  private User updatedBy;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  protected DayNote() {}

  DayNote(LocalDate day) {
    this.day = day;
  }

  public Long getId() {
    return id;
  }

  public LocalDate getDay() {
    return day;
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public User getUpdatedBy() {
    return updatedBy;
  }

  public void setUpdatedBy(User updatedBy) {
    this.updatedBy = updatedBy;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void setUpdatedAt(Instant updatedAt) {
    this.updatedAt = updatedAt;
  }
}
