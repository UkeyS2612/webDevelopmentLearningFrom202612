package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceExportServiceTest {

    @Mock
    private AttendanceMapper attendanceMapper;

    @Mock
    private UserMapper userMapper;

    @Spy
    private CryptoHelper cryptoHelper = new CryptoHelper("kintai-dev-secret-key", "kintai-dev-hmac-key");

    @InjectMocks
    private AttendanceExportService exportService;

    @Test
    void exportMonthlyExcel_buildsReadableWorkbookWithSummary() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setName("管理 太郎");
        user.setLoginId("admin");

        AttendanceRecord rec = new AttendanceRecord();
        rec.setUserId(1L);
        rec.setWorkDate(LocalDate.of(2026, 12, 1));
        rec.setStartTime(LocalTime.of(9, 0));
        rec.setEndTime(LocalTime.of(18, 0));
        rec.setEndDate(LocalDate.of(2026, 12, 1));
        rec.setBreakMinutes(60);
        rec.setLateNightBreakMinutes(0);
        rec.setAttendanceType("通常勤務");
        rec.setWorkLocationType("出社");
        rec.setRemarks("テスト備考");

        when(userMapper.findById(1L, "kintai-dev-secret-key")).thenReturn(user);
        when(attendanceMapper.findByDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(rec));

        byte[] bytes = exportService.exportMonthlyExcel(1L, 2026, 12);
        assertTrue(bytes.length > 0);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            var sheet = wb.getSheet("2026年12月");
            assertNotNull(sheet);
            assertEquals("勤務表（2026年 12月）", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("2026-12-01", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals("8h 00m", sheet.getRow(4).getCell(8).getStringCellValue());
            assertEquals("合計", sheet.getRow(35).getCell(0).getStringCellValue());
            assertEquals("8h 00m", sheet.getRow(35).getCell(8).getStringCellValue());
        }
    }
}
