package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.service.AttendanceFetchService;
import com.webDevelopmentLearning.kintai.service.AttendanceSaveService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/attendances")
public class AttendanceController {

    private final AttendanceFetchService fetchService;
    private final AttendanceSaveService saveService;

    public AttendanceController(
            AttendanceFetchService fetchService,
            AttendanceSaveService saveService
    ) {
        this.fetchService = fetchService;
        this.saveService = saveService;
    }

    @GetMapping
    public List<AttendanceRecord> getMonthlyAttendances(
            @RequestParam Long userId,
            @RequestParam int year,
            @RequestParam int month
    ) {
        return fetchService.getMonthlyRecords(userId, year, month);
    }

    @PostMapping
    public ResponseEntity<AttendanceRecord> createAttendance(@RequestBody AttendanceRecord record) {
        if (record.getUserId() == null || record.getWorkDate() == null || record.getAttendanceType() == null || record.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(saveService.create(record));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AttendanceRecord> updateAttendance(
            @PathVariable Long id,
            @RequestBody AttendanceRecord record
    ) {
        if (record.getUserId() == null || record.getWorkDate() == null || record.getAttendanceType() == null || record.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(saveService.update(id, record));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAttendance(@PathVariable Long id) {
        saveService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
