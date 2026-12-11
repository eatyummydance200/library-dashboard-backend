package dev.library.staff;

import jakarta.persistence.*;

@Entity
@Table(name = "staff", uniqueConstraints = {@UniqueConstraint(columnNames = {"name"})})
public class Staff {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "name", length = 20, nullable = false)
  private String name;

  @Column(name = "phone", length = 20, nullable = false)
  private String phone;

  @Column(name = "active", nullable = false)
  private boolean active = true;

  @Enumerated(EnumType.STRING)
  @Column(name = "work_type", length = 16)
  private WorkType workType;

  /** 대시보드를 쓰기 전에 일한 시간(분). */
  @Column(name = "prior_minutes", nullable = false)
  private int priorMinutes;

  protected Staff() {}

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public WorkType getWorkType() {
    return workType;
  }

  public void setWorkType(WorkType workType) {
    this.workType = workType;
  }

  public int getPriorMinutes() {
    return priorMinutes;
  }

  public void setPriorMinutes(int priorMinutes) {
    this.priorMinutes = priorMinutes;
  }
}
