package dev.library.staff;

import dev.library.common.exception.AppException;
import java.time.LocalDate;
import java.util.Locale;

/** 근로 유형. 미지정은 null. */
public enum WorkType {
  NATIONAL, SERVICE4, SERVICE6;

  public String apiValue() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static String apiValue(WorkType type) {
    return type == null ? null : type.apiValue();
  }

  /** "national"·"service4"·"service6" 또는 null(미지정). */
  public static WorkType parse(Object value) {
    if (value == null) return null;
    for (var type : values()) if (type.apiValue().equals(value)) return type;
    throw new AppException(400, "근로 유형을 확인해주세요.");
  }

  public record Term(LocalDate start, LocalDate end) {}

  /** 근로 기간(양끝 포함). 미지정은 SERVICE6과 같고, 모든 유형 중 가장 넓다. */
  // ponytail: 봄 학기(3월~) 기간 미정이라 가을 기간만 계산. 정해지면 여기 갱신
  public static Term term(WorkType type, LocalDate today) {
    int year = today.getMonthValue() >= 9 ? today.getYear() : today.getYear() - 1;
    LocalDate end = type == NATIONAL ? LocalDate.of(year + 1, 2, 12)
        : type == SERVICE4 ? LocalDate.of(year, 12, 31)
        : LocalDate.of(year + 1, 3, 1).minusDays(1);
    return new Term(LocalDate.of(year, 9, 1), end);
  }
}
