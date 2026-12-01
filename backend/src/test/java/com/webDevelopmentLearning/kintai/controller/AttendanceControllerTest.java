package com.webDevelopmentLearning.kintai.controller;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttendanceControllerTest {

    @Test
    void buildExportFilename_formatsBaseNameWith24HourTimestampAndMillis() {
        LocalDateTime exportedAt = LocalDateTime.of(2026, 12, 1, 17, 47, 15, 123_000_000);
        String filename = AttendanceController.buildExportFilename(2026, 12, exportedAt);
        assertEquals("kintai_2026-12_20261201174715.123.xlsx", filename);
    }
}
