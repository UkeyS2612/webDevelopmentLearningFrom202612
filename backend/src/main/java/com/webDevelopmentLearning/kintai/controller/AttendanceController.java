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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 勤怠データの取得・登録・更新・削除および Excel 出力を提供する REST コントローラ。
 * 全エンドポイントでセッション認証および対象社員へのアクセス権チェックを行う。
 */
@RestController
@RequestMapping("/api/attendances")
@RequiredArgsConstructor
public class AttendanceController {

    /** Excel (.xlsx) ダウンロードレスポンス用の Content-Type */
    private static final MediaType EXCEL_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );
    private static final DateTimeFormatter EXPORT_TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss.SSS");

    private final AttendanceFetchService fetchService;
    private final AttendanceSaveService saveService;
    private final AttendanceExportService exportService;
    private final AuthService authService;

    /**
     * 指定社員・指定年月の勤怠レコード一覧を取得する。
     */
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

    /**
     * 指定社員・指定年月の月次勤務表を Excel ファイルとしてダウンロード出力する。
     * {@link IOException} は {@code GlobalExceptionHandler} で一括処理するため catch しない。
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportMonthlyAttendances(
            @RequestParam Long userId,
            @RequestParam int year,
            @RequestParam int month,
            HttpSession session
    ) throws IOException {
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

    /** 出力日時付きのエクスポートファイル名を生成する */
    static String buildExportFilename(int year, int month, LocalDateTime exportedAt) {
        return String.format("kintai_%d-%02d_%s.xlsx", year, month, exportedAt.format(EXPORT_TIMESTAMP_FORMAT));
    }

    /**
     * 勤怠レコードを新規登録し、登録後の対象月の勤怠一覧を返す。
     */
    @PostMapping
    public ResponseEntity<List<AttendanceRecord>> createAttendance(
            @RequestBody AttendanceRecord record,
            HttpSession session
    ) {
        if (record.getUserId() == null || record.getWorkDate() == null || record.getAttendanceType() == null || record.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        authService.assertCanAccessUser(session, record.getUserId());
        return ResponseEntity.ok(saveService.create(record));
    }

    /**
     * 既存の勤怠レコードを更新し、更新後の対象月の勤怠一覧を返す（楽観的ロック付き）。
     */
    @PutMapping("/{id}")
    public ResponseEntity<List<AttendanceRecord>> updateAttendance(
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

    /**
     * 指定IDの勤怠レコードを削除し、削除後の対象月の勤怠一覧を返す。
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<List<AttendanceRecord>> deleteAttendance(
            @PathVariable Long id,
            HttpSession session
    ) {
        // 削除対象が存在する場合は、そのデータの所有者へのアクセス権を検証する
        AttendanceRecord existing = fetchService.getById(id);
        if (existing != null) {
            authService.assertCanAccessUser(session, existing.getUserId());
        } else {
            authService.requireSessionUser(session);
        }
        return ResponseEntity.ok(saveService.delete(id));
    }
}
