package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.generated.api.AttendanceApi;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceCreateRequest;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceResponse;
import com.webDevelopmentLearning.kintai.generated.model.AttendanceUpdateRequest;
import com.webDevelopmentLearning.kintai.service.AttendanceExportService;
import com.webDevelopmentLearning.kintai.service.AttendanceFetchService;
import com.webDevelopmentLearning.kintai.service.AttendanceSaveService;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.util.DtoMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 勤怠データの取得・登録・更新・削除および Excel 出力を提供する REST コントローラ。
 * OpenAPI から生成された {@link AttendanceApi} インターフェースを実装する。
 */
@RestController
@RequiredArgsConstructor
public class AttendanceController implements AttendanceApi {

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

    @Override
    public ResponseEntity<List<AttendanceResponse>> getMonthlyAttendances(Long userId, Integer year, Integer month) {
        authService.assertCanAccessUser(userId);
        return ResponseEntity.ok(
                DtoMapper.toAttendanceResponseList(fetchService.getMonthlyRecords(userId, year, month))
        );
    }

    /**
     * 指定社員・指定年月の月次勤務表を Excel ファイルとしてダウンロード出力する。
     * {@link IOException} は {@code @SneakyThrows} 経由で {@code GlobalExceptionHandler} へ委譲する。
     */
    @Override
    @SneakyThrows(IOException.class)
    public ResponseEntity<Resource> exportMonthlyAttendances(Long userId, Integer year, Integer month) {
        authService.assertCanAccessUser(userId);
        byte[] bytes = exportService.exportMonthlyExcel(userId, year, month);
        String filename = buildExportFilename(year, month, LocalDateTime.now());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(EXCEL_MEDIA_TYPE);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build()
        );
        return ResponseEntity.ok().headers(headers).body(new ByteArrayResource(bytes));
    }

    /** 出力日時付きのエクスポートファイル名を生成する */
    static String buildExportFilename(int year, int month, LocalDateTime exportedAt) {
        return String.format("kintai_%d-%02d_%s.xlsx", year, month, exportedAt.format(EXPORT_TIMESTAMP_FORMAT));
    }

    @Override
    public ResponseEntity<List<AttendanceResponse>> createAttendance(AttendanceCreateRequest req) {
        if (req.getUserId() == null || req.getWorkDate() == null || req.getAttendanceType() == null || req.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        authService.assertCanAccessUser(req.getUserId());
        return ResponseEntity.ok(
                DtoMapper.toAttendanceResponseList(saveService.create(DtoMapper.toAttendanceEntity(req)))
        );
    }

    @Override
    public ResponseEntity<List<AttendanceResponse>> updateAttendance(Long id, AttendanceUpdateRequest req) {
        if (req.getUserId() == null || req.getWorkDate() == null || req.getAttendanceType() == null || req.getWorkLocationType() == null) {
            return ResponseEntity.badRequest().build();
        }
        authService.assertCanAccessUser(req.getUserId());
        return ResponseEntity.ok(
                DtoMapper.toAttendanceResponseList(saveService.update(id, DtoMapper.toAttendanceEntity(req)))
        );
    }

    @Override
    public ResponseEntity<List<AttendanceResponse>> deleteAttendance(Long id) {
        // 削除対象が存在する場合は、そのデータの所有者へのアクセス権を検証する
        AttendanceRecord existing = fetchService.getById(id);
        if (existing != null) {
            authService.assertCanAccessUser(existing.getUserId());
        } else {
            authService.requireSessionUser();
        }
        return ResponseEntity.ok(DtoMapper.toAttendanceResponseList(saveService.delete(id)));
    }
}
