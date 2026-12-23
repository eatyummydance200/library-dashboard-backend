package dev.library.term;

import dev.library.common.exception.AppException;
import java.util.Locale;

/** 기간 종류. API 값은 소문자 "semester"·"vacation". */
public enum TermKind {
  SEMESTER(540, 1320), VACATION(540, 1020);

  private final int displayStart;
  private final int displayEnd;

  TermKind(int displayStart, int displayEnd) {
    this.displayStart = displayStart;
    this.displayEnd = displayEnd;
  }

  /** 표시 시간대 기본값(분). 학기 09~22시, 방학 09~17시. */
  public int displayStart() {
    return displayStart;
  }

  public int displayEnd() {
    return displayEnd;
  }

  public String apiValue() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static TermKind parse(Object value) {
    for (var kind : values()) if (kind.apiValue().equals(value)) return kind;
    throw new AppException(400, "기간 종류를 확인해주세요.");
  }
}
