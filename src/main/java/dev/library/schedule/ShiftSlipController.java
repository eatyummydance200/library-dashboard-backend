package dev.library.schedule;

import dev.library.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class ShiftSlipController {
  private final ShiftSlipService service;

  public ShiftSlipController(ShiftSlipService service) {
    this.service = service;
  }

  @GetMapping("/api/shift-slips")
  Object list(@RequestParam(required = false) String week) {
    return service.list(week);
  }

  @PostMapping("/api/shift-slips")
  ResponseEntity<?> create(@RequestBody Map<String, Object> d, HttpServletRequest r) {
    return ResponseEntity.status(201).body(service.create(d, (CurrentUser) r.getAttribute("user")));
  }

  @PutMapping("/api/shift-slips/{id}")
  Object update(@PathVariable long id, @RequestBody Map<String, Object> d, HttpServletRequest r) {
    return service.update(id, d, (CurrentUser) r.getAttribute("user"));
  }

  @DeleteMapping("/api/shift-slips/{id}")
  Object delete(@PathVariable long id, HttpServletRequest r) {
    return service.delete(id, (CurrentUser) r.getAttribute("user"));
  }

  @PostMapping("/api/shift-slips/{id}/confirm")
  Object confirm(@PathVariable long id, HttpServletRequest r) {
    return service.confirm(id, (CurrentUser) r.getAttribute("user"));
  }
}
