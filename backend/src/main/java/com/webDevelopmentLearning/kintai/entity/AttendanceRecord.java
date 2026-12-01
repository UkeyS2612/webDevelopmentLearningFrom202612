package com.webDevelopmentLearning.kintai.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class AttendanceRecord {
    private Long id;
    private Long userId;
    private LocalDate workDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate endDate;
    private Integer breakMinutes;
    private Integer lateNightBreakMinutes;
    private String attendanceType;
    private String workLocationType;
    private String remarks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
