package dev.library.term;

import dev.library.security.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class TermController {
  private final TermService service;

  public TermController(TermService service) {
    this.service = service;
  }

  @GetMapping("/api/terms")
  Object terms() {
    return service.terms();
  }

  @PostMapping("/api/terms")
  ResponseEntity<?> addTerm(@RequestBody Map<String, Object> d, HttpServletRequest r) {
    return ResponseEntity.status(201).body(service.addTerm(d, (CurrentUser) r.getAttribute("user")));
  }

  @PutMapping("/api/terms/{id}")
  Object saveTerm(@PathVariable long id, @RequestBody Map<String, Object> d, HttpServletRequest r) {
    return service.saveTerm(id, d, (CurrentUser) r.getAttribute("user"));
  }

  @DeleteMapping("/api/terms/{id}")
  Object deleteTerm(@PathVariable long id, HttpServletRequest r) {
    return service.deleteTerm(id, (CurrentUser) r.getAttribute("user"));
  }

  @GetMapping("/api/holidays")
  Object holidays() {
    return service.holidays();
  }

  @PostMapping("/api/holidays")
  ResponseEntity<?> addHoliday(@RequestBody Map<String, Object> d, HttpServletRequest r) {
    return ResponseEntity.status(201).body(service.addHoliday(d, (CurrentUser) r.getAttribute("user")));
  }

  @PutMapping("/api/holidays/{id}")
  Object saveHoliday(@PathVariable long id, @RequestBody Map<String, Object> d, HttpServletRequest r) {
    return service.saveHoliday(id, d, (CurrentUser) r.getAttribute("user"));
  }

  @DeleteMapping("/api/holidays/{id}")
  Object deleteHoliday(@PathVariable long id, HttpServletRequest r) {
    return service.deleteHoliday(id, (CurrentUser) r.getAttribute("user"));
  }

  @PutMapping("/api/notes/{day}")
  Object saveNote(@PathVariable String day, @RequestBody Map<String, Object> d, HttpServletRequest r) {
    return service.saveNote(day, d, (CurrentUser) r.getAttribute("user"));
  }

  @DeleteMapping("/api/notes/{day}")
  Object deleteNote(@PathVariable String day, HttpServletRequest r) {
    return service.deleteNote(day, (CurrentUser) r.getAttribute("user"));
  }
}
