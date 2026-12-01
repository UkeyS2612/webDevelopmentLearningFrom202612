package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.service.AttendanceExportService;
import com.webDevelopmentLearning.kintai.service.AttendanceFetchService;
import com.webDevelopmentLearning.kintai.service.AttendanceSaveService;
import com.webDevelopmentLearning.kintai.service.AuthService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/api/attendances")
@RequiredArgsConstructor
public class AttendanceController {

    private static final MediaType EXCEL_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );
    private static final DateTimeFormatter EXPORT_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss.SSS");

    private final AttendanceFetchService fetchService;
    private final AttendanceSaveService saveService;
    private final AttendanceExportService exportService;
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

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportMonthlyAttendances(
            @RequestParam Long userId,
            @RequestParam int year,
            @RequestParam int month,
            HttpSession session
    ) {
        authService.assertCanAccessUser(session, userId);
        byte[] bytes = exportService.exportMonthlyExcel(userId, year, month);
        String filename = buildExportFilename(year, month, LocalDateTime.now());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(EXCEL_MEDIA_TYPE);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build()
        );
        return ResponseEntity.ok().headers(headers).body(bytes);
    }

    static String buildExportFilename(int year, int month, LocalDateTime exportedAt) {
        return String.format("kintai_%d-%02d_%s.xlsx", year, month, exportedAt.format(EXPORT_TIMESTAMP_FORMAT));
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
