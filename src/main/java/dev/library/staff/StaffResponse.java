package dev.library.staff;
import com.fasterxml.jackson.annotation.JsonProperty;
public record StaffResponse(Long id, String name, String phone, int active, @JsonProperty("work_type") String workType) {
  public static StaffResponse from(Staff staff) {
    return new StaffResponse(staff.getId(), staff.getName(), staff.getPhone(), staff.isActive() ? 1 : 0,
        WorkType.apiValue(staff.getWorkType()));
  }
}
