package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 月次勤務表の Excel (.xlsx) 出力サービス
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AttendanceExportService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] WEEKDAYS = {"", "月", "火", "水", "木", "金", "土", "日"};

    private final AttendanceMapper attendanceMapper;
    private final UserMapper userMapper;
    private final CryptoHelper cryptoHelper;

    /**
     * 指定社員・指定年月の月次勤務表を Excel (.xlsx) バイト配列として生成する。
     * 発生した {@link IOException} は呼び出し元（{@code GlobalExceptionHandler}）へそのまま伝播させる。
     *
     * @param userId 対象社員ID
     * @param year   対象年
     * @param month  対象月
     * @return 生成された Excel ファイルのバイト配列
     * @throws IOException Excel ワークブックの書き出しに失敗した場合
     */
    public byte[] exportMonthlyExcel(Long userId, int year, int month) throws IOException {
        // 対象社員情報を DB から取得・復号
        User user = userMapper.findById(userId, cryptoHelper.getCryptoKey());
        if (user == null) {
            throw new IllegalArgumentException(ErrorMessages.USER_NOT_FOUND);
        }

        // 月初〜月末の勤怠レコードを DB から取得し、日付キーの Map に変換
        YearMonth ym = YearMonth.of(year, month);
        List<AttendanceRecord> records = attendanceMapper.findByDateRange(userId, ym.atDay(1), ym.atEndOfMonth());
        Map<LocalDate, AttendanceRecord> byDate = records.stream()
                .collect(Collectors.toMap(AttendanceRecord::getWorkDate, Function.identity(), (a, b) -> b));
        int daysInMonth = ym.lengthOfMonth();

        // サマリー集計（欠勤・有給を除いた出勤日数、在宅日数、総実働時間、総休憩時間）
        long workingDays = records.stream()
                .filter(r -> !"欠勤".equals(r.getAttendanceType()) && !"有給休暇".equals(r.getAttendanceType()))
                .count();
        long remoteDays = records.stream()
                .filter(r -> "在宅".equals(r.getWorkLocationType()) && !"有給休暇".equals(r.getAttendanceType()))
                .count();
        long totalWorkingMinutes = records.stream()
                .mapToLong(this::calcWorkingMinutes)
                .sum();
        long totalBreakMinutes = records.stream()
                .mapToLong(r -> safeInt(r.getBreakMinutes()) + safeInt(r.getLateNightBreakMinutes()))
                .sum();

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(String.format("%d年%02d月", year, month));
            sheet.createFreezePane(0, 4);

            Styles styles = new Styles(wb);

            // Row 0: Title
            Row titleRow = sheet.createRow(0);
            titleRow.setHeightInPoints(28);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(String.format("勤務表（%d年 %02d月）", year, month));
            titleCell.setCellStyle(styles.title);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 9));

            // Row 1: Summary meta
            Row metaRow = sheet.createRow(1);
            metaRow.setHeightInPoints(22);
            setMetaCell(metaRow, 0, "対象社員: " + user.getName() + " (" + user.getLoginId() + ")", styles.meta);
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, 3));
            setMetaCell(metaRow, 4, "出勤日数: " + workingDays + "日", styles.meta);
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 4, 5));
            setMetaCell(metaRow, 6, "在宅日数: " + remoteDays + "日", styles.meta);
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 6, 7));
            setMetaCell(metaRow, 8, "総実働: " + formatMinutes(totalWorkingMinutes), styles.meta);
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 8, 9));

            // Row 2: Spacer
            Row spacer = sheet.createRow(2);
            spacer.setHeightInPoints(8);

            // Row 3: Table Header
            String[] headers = {
                    "日付", "曜日", "勤怠区分", "在宅区分",
                    "開始時刻", "終了時刻", "休憩(分)", "深夜休憩(分)",
                    "実働時間", "備考"
            };
            Row headerRow = sheet.createRow(3);
            headerRow.setHeightInPoints(24);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(styles.header);
            }

            // Rows 4..: Daily rows
            int rowIdx = 4;
            for (int d = 1; d <= daysInMonth; d++) {
                LocalDate date = ym.atDay(d);
                AttendanceRecord rec = byDate.get(date);
                DayOfWeek dow = date.getDayOfWeek();
                boolean isSat = dow == DayOfWeek.SATURDAY;
                boolean isSun = dow == DayOfWeek.SUNDAY;

                Row row = sheet.createRow(rowIdx++);
                row.setHeightInPoints(20);

                CellStyle center = isSat ? styles.satCenter : isSun ? styles.sunCenter : styles.center;
                CellStyle left = isSat ? styles.satLeft : isSun ? styles.sunLeft : styles.left;
                CellStyle right = isSat ? styles.satRight : isSun ? styles.sunRight : styles.right;

                setCell(row, 0, date.toString(), center);
                setCell(row, 1, WEEKDAYS[dow.getValue()], center);

                if (rec != null) {
                    setCell(row, 2, nullSafe(rec.getAttendanceType()), center);
                    setCell(row, 3, rec.getWorkLocationType() != null && !rec.getWorkLocationType().isBlank()
                            ? rec.getWorkLocationType() : "—", center);
                    setCell(row, 4, rec.getStartTime() != null ? rec.getStartTime().format(TIME_FMT) : "—", center);

                    String endText = "—";
                    if (rec.getEndTime() != null) {
                        endText = rec.getEndTime().format(TIME_FMT);
                        if (rec.getEndDate() != null && rec.getEndDate().isAfter(rec.getWorkDate())) {
                            endText += " (+1日)";
                        }
                    }
                    setCell(row, 5, endText, center);
                    setNumCell(row, 6, safeInt(rec.getBreakMinutes()), right);
                    setNumCell(row, 7, safeInt(rec.getLateNightBreakMinutes()), right);
                    long mins = calcWorkingMinutes(rec);
                    setCell(row, 8, (rec.getStartTime() != null && rec.getEndTime() != null) ? formatMinutes(mins) : "—", right);
                    setCell(row, 9, nullSafe(rec.getRemarks()), left);
                } else {
                    setCell(row, 2, "—", center);
                    setCell(row, 3, "—", center);
                    setCell(row, 4, "—", center);
                    setCell(row, 5, "—", center);
                    setCell(row, 6, "—", right);
                    setCell(row, 7, "—", right);
                    setCell(row, 8, "—", right);
                    setCell(row, 9, "", left);
                }
            }

            // Total Row
            Row totalRow = sheet.createRow(rowIdx);
            totalRow.setHeightInPoints(24);
            for (int i = 0; i < headers.length; i++) {
                Cell c = totalRow.createCell(i);
                c.setCellStyle(styles.totalCenter);
            }
            totalRow.getCell(0).setCellValue("合計");
            totalRow.getCell(2).setCellValue("出勤 " + workingDays + "日");
            totalRow.getCell(6).setCellValue(totalBreakMinutes + "分");
            totalRow.getCell(6).setCellStyle(styles.totalRight);
            totalRow.getCell(8).setCellValue(formatMinutes(totalWorkingMinutes));
            totalRow.getCell(8).setCellStyle(styles.totalRight);

            int[] widths = {14, 7, 13, 11, 11, 15, 11, 13, 12, 34};
            for (int i = 0; i < widths.length; i++) {
                sheet.setColumnWidth(i, widths[i] * 256);
            }

            wb.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 1日分の実働時間（分）を計算する。
     * 翌日退勤（{@code endDate > workDate}）を考慮して開始〜終了の差分を取り、通常休憩＋深夜休憩を差し引く。
     */
    private long calcWorkingMinutes(AttendanceRecord rec) {
        if (rec.getWorkDate() == null || rec.getStartTime() == null || rec.getEndTime() == null) {
            return 0;
        }
        LocalDate endDate = rec.getEndDate() != null ? rec.getEndDate() : rec.getWorkDate();
        LocalDateTime start = LocalDateTime.of(rec.getWorkDate(), rec.getStartTime());
        LocalDateTime end = LocalDateTime.of(endDate, rec.getEndTime());
        long diff = Duration.between(start, end).toMinutes();
        long breaks = (long) safeInt(rec.getBreakMinutes()) + safeInt(rec.getLateNightBreakMinutes());
        return Math.max(0, diff - breaks);
    }

    /** null の Integer を 0 として扱う補助メソッド */
    private int safeInt(Integer v) {
        return v == null ? 0 : v;
    }

    /** null の文字列を空文字に変換する補助メソッド */
    private String nullSafe(String s) {
        return s == null ? "" : s;
    }

    /** 分数を「○h ○○m」形式の文字列に整形する */
    private String formatMinutes(long minutes) {
        long h = minutes / 60;
        long m = minutes % 60;
        return String.format("%dh %02dm", h, m);
    }

    private void setMetaCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void setCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private void setNumCell(Row row, int col, int value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private static class Styles {
        final CellStyle title;
        final CellStyle meta;
        final CellStyle header;
        final CellStyle center;
        final CellStyle left;
        final CellStyle right;
        final CellStyle satCenter;
        final CellStyle satLeft;
        final CellStyle satRight;
        final CellStyle sunCenter;
        final CellStyle sunLeft;
        final CellStyle sunRight;
        final CellStyle totalCenter;
        final CellStyle totalRight;

        Styles(XSSFWorkbook wb) {
            Font baseFont = wb.createFont();
            baseFont.setFontName("Yu Gothic UI");
            baseFont.setFontHeightInPoints((short) 10);

            XSSFFont titleFont = wb.createFont();
            titleFont.setFontName("Yu Gothic UI");
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setBold(true);
            titleFont.setColor(new XSSFColor(new byte[]{(byte) 30, (byte) 27, (byte) 75}, null));

            title = wb.createCellStyle();
            title.setFont(titleFont);
            title.setVerticalAlignment(VerticalAlignment.CENTER);

            XSSFFont metaFont = wb.createFont();
            metaFont.setFontName("Yu Gothic UI");
            metaFont.setFontHeightInPoints((short) 10);
            metaFont.setBold(true);
            meta = wb.createCellStyle();
            meta.setFont(metaFont);
            meta.setVerticalAlignment(VerticalAlignment.CENTER);

            XSSFFont headerFont = wb.createFont();
            headerFont.setFontName("Yu Gothic UI");
            headerFont.setFontHeightInPoints((short) 10);
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());

            XSSFCellStyle hdr = wb.createCellStyle();
            hdr.setFont(headerFont);
            hdr.setFillForegroundColor(new XSSFColor(new byte[]{(byte) 79, (byte) 70, (byte) 229}, null));
            hdr.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            hdr.setAlignment(HorizontalAlignment.CENTER);
            hdr.setVerticalAlignment(VerticalAlignment.CENTER);
            applyThinBorders(hdr);
            header = hdr;

            center = createDataStyle(wb, baseFont, HorizontalAlignment.CENTER, null);
            left = createDataStyle(wb, baseFont, HorizontalAlignment.LEFT, null);
            right = createDataStyle(wb, baseFont, HorizontalAlignment.RIGHT, null);

            byte[] satBg = new byte[]{(byte) 239, (byte) 246, (byte) 255};
            satCenter = createDataStyle(wb, baseFont, HorizontalAlignment.CENTER, satBg);
            satLeft = createDataStyle(wb, baseFont, HorizontalAlignment.LEFT, satBg);
            satRight = createDataStyle(wb, baseFont, HorizontalAlignment.RIGHT, satBg);

            byte[] sunBg = new byte[]{(byte) 255, (byte) 241, (byte) 242};
            sunCenter = createDataStyle(wb, baseFont, HorizontalAlignment.CENTER, sunBg);
            sunLeft = createDataStyle(wb, baseFont, HorizontalAlignment.LEFT, sunBg);
            sunRight = createDataStyle(wb, baseFont, HorizontalAlignment.RIGHT, sunBg);

            XSSFFont totalFont = wb.createFont();
            totalFont.setFontName("Yu Gothic UI");
            totalFont.setFontHeightInPoints((short) 10);
            totalFont.setBold(true);
            byte[] totalBg = new byte[]{(byte) 241, (byte) 245, (byte) 249};
            totalCenter = createDataStyle(wb, totalFont, HorizontalAlignment.CENTER, totalBg);
            totalCenter.setBorderTop(BorderStyle.MEDIUM);
            totalRight = createDataStyle(wb, totalFont, HorizontalAlignment.RIGHT, totalBg);
            totalRight.setBorderTop(BorderStyle.MEDIUM);
        }

        private XSSFCellStyle createDataStyle(XSSFWorkbook wb, Font font, HorizontalAlignment align, byte[] rgb) {
            XSSFCellStyle st = wb.createCellStyle();
            st.setFont(font);
            st.setAlignment(align);
            st.setVerticalAlignment(VerticalAlignment.CENTER);
            if (rgb != null) {
                st.setFillForegroundColor(new XSSFColor(rgb, null));
                st.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            applyThinBorders(st);
            return st;
        }

        private void applyThinBorders(CellStyle st) {
            st.setBorderTop(BorderStyle.THIN);
            st.setBorderBottom(BorderStyle.THIN);
            st.setBorderLeft(BorderStyle.THIN);
            st.setBorderRight(BorderStyle.THIN);
            st.setTopBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            st.setBottomBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            st.setLeftBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
            st.setRightBorderColor(IndexedColors.GREY_25_PERCENT.getIndex());
        }
    }
}
