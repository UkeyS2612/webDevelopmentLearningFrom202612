package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.service.AttendanceFetchService;
import com.webDevelopmentLearning.kintai.service.AttendanceSaveService;
import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/attendances")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceFetchService fetchService;
    private final AttendanceSaveService saveService;
    private final AuthService authService;

    @GetMapping
    public List<AttendanceRecord> getMonthlyAttendances(
            @RequestParam Long userId,
            @RequestParam int year,
            @RequestParam int month,
            HttpSession session
    ) {
        authService.assertCanAccessUser(session, userId);
        return fetchService.getMonthlyRecords(userId, year, month);
    }

    @PostMapping
    public ResponseEntity<AttendanceRecord> createAttendance(
            @RequestBody AttendanceRecord record,
            HttpSession session
    ) {
        if (record.getUserId() == null || record.getWorkDate() == null || record.getAttendanceType() == null || record.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        authService.assertCanAccessUser(session, record.getUserId());
        return ResponseEntity.ok(saveService.create(record));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AttendanceRecord> updateAttendance(
            @PathVariable Long id,
            @RequestBody AttendanceRecord record,
            HttpSession session
    ) {
        if (record.getUserId() == null || record.getWorkDate() == null || record.getAttendanceType() == null || record.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        authService.assertCanAccessUser(session, record.getUserId());
        return ResponseEntity.ok(saveService.update(id, record));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAttendance(
            @PathVariable Long id,
            HttpSession session
    ) {
        AttendanceRecord existing = fetchService.getById(id);
        if (existing != null) {
            authService.assertCanAccessUser(session, existing.getUserId());
        } else {
            authService.requireSessionUser(session);
        }
        saveService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
