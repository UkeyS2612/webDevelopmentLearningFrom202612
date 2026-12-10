package com.webDevelopmentLearning.kintai.service;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.mapper.AttendanceMapper;
import com.webDevelopmentLearning.kintai.mapper.UserMapper;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AttendanceSaveServiceTest {

    @Mock
    private AttendanceMapper attendanceMapper;

    @Mock
    private UserMapper userMapper;

    @Spy
    private CryptoHelper cryptoHelper = new CryptoHelper("kintai-dev-secret-key", "kintai-dev-hmac-key");

    @InjectMocks
    private AttendanceSaveService service;

    private AttendanceRecord validRecord;

    @BeforeEach
    void setUp() {
        validRecord = new AttendanceRecord();
        validRecord.setUserId(1L);
        validRecord.setWorkDate(LocalDate.of(2026, 12, 1));
        validRecord.setStartTime(LocalTime.of(9, 0));
        validRecord.setEndTime(LocalTime.of(18, 0));
        validRecord.setAttendanceType("通常勤務");
        validRecord.setWorkLocationType("出社");
        lenient().when(userMapper.findById(1L, "kintai-dev-secret-key")).thenReturn(new User());
    }

    @Test
    void create_normalizesDefaultsAndInserts() {
        when(attendanceMapper.findByWorkDate(1L, validRecord.getWorkDate())).thenReturn(null);
        doAnswer(inv -> {
            AttendanceRecord r = inv.getArgument(0);
            r.setId(1L);
            return 1;
        }).when(attendanceMapper).insert(any(AttendanceRecord.class));
        when(attendanceMapper.findByDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(validRecord));

        List<AttendanceRecord> result = service.create(validRecord);

        assertEquals(1, result.size());
        assertEquals(0, validRecord.getBreakMinutes());
        assertEquals(0, validRecord.getLateNightBreakMinutes());
        assertEquals(validRecord.getWorkDate(), validRecord.getEndDate());
        verify(attendanceMapper).insert(validRecord);
    }

    @Test
    void create_throwsConflictWhenWorkDateAlreadyExists() {
        when(attendanceMapper.findByWorkDate(1L, validRecord.getWorkDate())).thenReturn(new AttendanceRecord());

        assertThrows(OptimisticLockConflictException.class, () -> service.create(validRecord));
        verify(attendanceMapper, never()).insert(any());
    }

    @Test
    void create_throwsBadRequestWhenEndTimeBeforeStartTime() {
        validRecord.setEndTime(LocalTime.of(8, 30));

        assertThrows(IllegalArgumentException.class, () -> service.create(validRecord));
        verify(attendanceMapper, never()).insert(any());
    }

    @Test
    void create_allowsOvernightWhenEndDateIsNextDay() {
        validRecord.setStartTime(LocalTime.of(22, 0));
        validRecord.setEndTime(LocalTime.of(5, 0));
        validRecord.setEndDate(LocalDate.of(2026, 12, 2));

        when(attendanceMapper.findByWorkDate(1L, validRecord.getWorkDate())).thenReturn(null);
        when(attendanceMapper.insert(any())).thenReturn(1);
        when(attendanceMapper.findByDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(validRecord));

        assertDoesNotThrow(() -> service.create(validRecord));
    }

    @Test
    void create_throwsBadRequestWhenUserDoesNotExist() {
        validRecord.setUserId(999L);
        when(userMapper.findById(999L, "kintai-dev-secret-key")).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () -> service.create(validRecord));
        verify(attendanceMapper, never()).insert(any());
    }

    @Test
    void update_throwsConflictWhenOptimisticLockFails() {
        validRecord.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        when(attendanceMapper.updateWithOptimisticLock(any())).thenReturn(0);

        assertThrows(OptimisticLockConflictException.class, () -> service.update(1L, validRecord));
    }

    @Test
    void delete_deletesAndReturnsMonthlyRecords() {
        when(attendanceMapper.findById(1L)).thenReturn(validRecord);
        when(attendanceMapper.findByDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of());

        List<AttendanceRecord> result = service.delete(1L);

        assertTrue(result.isEmpty());
        verify(attendanceMapper).deleteById(1L);
    }

    @Test
    void delete_throwsConflictWhenAlreadyDeleted() {
        when(attendanceMapper.findById(1L)).thenReturn(null);

        assertThrows(OptimisticLockConflictException.class, () -> service.delete(1L));
        verify(attendanceMapper, never()).deleteById(any());
    }

    @Test
    void create_clearsWorkLocationTypeForPaidLeaveAndAbsence() {
        validRecord.setAttendanceType("有給休暇");
        validRecord.setWorkLocationType("出社");
        validRecord.setStartTime(null);
        validRecord.setEndTime(null);
        when(attendanceMapper.findByWorkDate(1L, validRecord.getWorkDate())).thenReturn(null);
        when(attendanceMapper.insert(any())).thenReturn(1);
        when(attendanceMapper.findByDateRange(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(validRecord));

        service.create(validRecord);
        assertNull(validRecord.getWorkLocationType());
    }

    @Test
    void create_throwsBadRequestWhenWorkLocationTypeMissingForWorkingDay() {
        validRecord.setAttendanceType("通常勤務");
        validRecord.setWorkLocationType(null);

        assertThrows(IllegalArgumentException.class, () -> service.create(validRecord));
        verify(attendanceMapper, never()).insert(any());
    }

    @Test
    void create_throwsConflictWhenConcurrentInsertThrowsDuplicateKey() {
        when(attendanceMapper.findByWorkDate(1L, validRecord.getWorkDate())).thenReturn(null);
        when(attendanceMapper.insert(any())).thenThrow(new DuplicateKeyException("uq_attendance_records_user_work_date"));

        assertThrows(OptimisticLockConflictException.class, () -> service.create(validRecord));
    }
}
