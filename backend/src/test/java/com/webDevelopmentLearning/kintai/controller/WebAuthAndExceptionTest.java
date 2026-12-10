package com.webDevelopmentLearning.kintai.controller;

import com.webDevelopmentLearning.kintai.constant.ErrorMessages;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.exception.ForbiddenException;
import com.webDevelopmentLearning.kintai.exception.GlobalExceptionHandler;
import com.webDevelopmentLearning.kintai.exception.OptimisticLockConflictException;
import com.webDevelopmentLearning.kintai.exception.ResourceNotFoundException;
import com.webDevelopmentLearning.kintai.exception.UnauthorizedException;
import com.webDevelopmentLearning.kintai.security.AuthInterceptor;
import com.webDevelopmentLearning.kintai.service.AttendanceExportService;
import com.webDevelopmentLearning.kintai.service.AttendanceFetchService;
import com.webDevelopmentLearning.kintai.service.AttendanceSaveService;
import com.webDevelopmentLearning.kintai.service.AuthService;
import com.webDevelopmentLearning.kintai.service.RoleGroupService;
import com.webDevelopmentLearning.kintai.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.time.DateTimeException;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link AuthInterceptor}（認証・管理者認可）および {@link GlobalExceptionHandler}（統一エラーJSON返却）が
 * 実際の Spring MVC リクエスト処理上で正しく動作することを検証する {@link MockMvc} テスト。
 */
@WebMvcTest(controllers = {AuthController.class, MasterController.class, AttendanceController.class})
@Import({AuthInterceptor.class, GlobalExceptionHandler.class})
class WebAuthAndExceptionTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RoleGroupService roleGroupService;

    @MockitoBean
    private AttendanceFetchService attendanceFetchService;

    @MockitoBean
    private AttendanceSaveService attendanceSaveService;

    @MockitoBean
    private AttendanceExportService attendanceExportService;

    @Test
    void publicLoginEndpoint_allowsUnauthenticatedRequest() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setName("管理 太郎");
        user.setNameKana("かんりたろう");
        user.setLoginId("admin");
        user.setRoleGroupId(1L);
        user.setRoleGroupCode("ADMIN");
        user.setRoleGroupName("管理者");
        user.setCanViewAll(true);

        when(authService.authenticate("admin", "pass1234")).thenReturn(user);
        when(authService.rotateSession()).thenReturn(new org.springframework.mock.web.MockHttpSession());

        mockMvc.perform(post("/api/auth/login")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"admin\",\"password\":\"pass1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").value("admin"));
    }

    @Test
    void protectedEndpoint_returns401WhenNotLoggedIn() throws Exception {
        when(authService.requireSessionUser())
                .thenThrow(new UnauthorizedException(ErrorMessages.UNAUTHORIZED));

        mockMvc.perform(get("/api/role-groups"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(ErrorMessages.UNAUTHORIZED));
    }

    @Test
    void adminEndpoint_returns403WhenUserIsNotAdmin() throws Exception {
        when(authService.requireAdmin())
                .thenThrow(new ForbiddenException(ErrorMessages.FORBIDDEN));

        mockMvc.perform(get("/api/users/page"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ErrorMessages.FORBIDDEN));
    }

    @Test
    void adminEndpoint_returns200WhenUserIsAdmin() throws Exception {
        when(authService.requireAdmin()).thenReturn(new User());
        when(userService.findPage(null, 1, 20))
                .thenReturn(new com.webDevelopmentLearning.kintai.generated.model.UserPageResponse(
                        List.of(), 0L, 1, 20, 1
                ));

        mockMvc.perform(get("/api/users/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void conflictException_returns409JsonFromGlobalHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());
        when(attendanceSaveService.create(any()))
                .thenThrow(new OptimisticLockConflictException(ErrorMessages.WORK_DATE_ALREADY_EXISTS));

        mockMvc.perform(post("/api/attendances")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 1,
                                  "workDate": "2026-12-01",
                                  "startTime": "09:00",
                                  "endTime": "18:00",
                                  "endDate": "2026-12-01",
                                  "breakMinutes": 60,
                                  "lateNightBreakMinutes": 0,
                                  "attendanceType": "通常勤務",
                                  "workLocationType": "出社",
                                  "remarks": ""
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ErrorMessages.WORK_DATE_ALREADY_EXISTS));
    }

    @Test
    void badRequestException_returns400JsonFromGlobalHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());
        when(attendanceSaveService.create(any()))
                .thenThrow(new IllegalArgumentException(ErrorMessages.END_TIME_BEFORE_START_TIME));

        mockMvc.perform(post("/api/attendances")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 1,
                                  "workDate": "2026-12-01",
                                  "startTime": "18:00",
                                  "endTime": "09:00",
                                  "endDate": "2026-12-01",
                                  "breakMinutes": 0,
                                  "lateNightBreakMinutes": 0,
                                  "attendanceType": "通常勤務",
                                  "workLocationType": "出社",
                                  "remarks": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ErrorMessages.END_TIME_BEFORE_START_TIME));
    }

    @Test
    void unexpectedIOException_returns500JsonFromGlobalHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());
        when(attendanceExportService.exportMonthlyExcel(anyLong(), anyInt(), anyInt()))
                .thenThrow(new IOException("disk full"));

        mockMvc.perform(get("/api/attendances/export")
                        .param("userId", "1")
                        .param("year", "2026")
                        .param("month", "12"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("システムエラーが発生しました。"));
    }

    @Test
    void missingUserIdOnCreate_returnsUnified400JsonInsteadOfEmptyBody() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());

        mockMvc.perform(post("/api/attendances")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "workDate": "2026-12-01",
                                  "breakMinutes": 0,
                                  "lateNightBreakMinutes": 0,
                                  "attendanceType": "通常勤務",
                                  "workLocationType": "出社",
                                  "remarks": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ErrorMessages.USER_REQUIRED));
    }

    @Test
    void stateChangingRequest_returns403WhenCsrfHeaderMissing() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"admin\",\"password\":\"pass1234\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ErrorMessages.CSRF_HEADER_REQUIRED));
    }

    @Test
    void resourceNotFoundException_returns404JsonFromGlobalHandler() throws Exception {
        when(authService.requireAdmin()).thenReturn(new User());
        org.mockito.Mockito.doThrow(new ResourceNotFoundException(ErrorMessages.USER_NOT_FOUND))
                .when(userService).delete(999L);

        mockMvc.perform(delete("/api/users/999")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ErrorMessages.USER_NOT_FOUND));
    }

    @Test
    void invalidMonth_returns400JsonFromDateTimeExceptionHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());
        when(attendanceFetchService.getMonthlyRecords(1L, 2026, 13))
                .thenThrow(new DateTimeException("Invalid value for MonthOfYear (valid values 1 - 12): 13"));

        mockMvc.perform(get("/api/attendances")
                        .param("userId", "1")
                        .param("year", "2026")
                        .param("month", "13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ErrorMessages.INVALID_DATE_OR_TIME_FORMAT));
    }

    @Test
    void invalidTimeFormat_returns400JsonFromDateTimeExceptionHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());

        mockMvc.perform(post("/api/attendances")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 1,
                                  "workDate": "2026-12-01",
                                  "startTime": "99:99",
                                  "endTime": "18:00",
                                  "endDate": "2026-12-01",
                                  "breakMinutes": 60,
                                  "lateNightBreakMinutes": 0,
                                  "attendanceType": "通常勤務",
                                  "workLocationType": "出社",
                                  "remarks": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ErrorMessages.INVALID_DATE_OR_TIME_FORMAT));
    }

    @Test
    void dataIntegrityViolation_returns409JsonFromGlobalHandler() throws Exception {
        when(authService.requireSessionUser()).thenReturn(new User());
        when(attendanceSaveService.create(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        mockMvc.perform(post("/api/attendances")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": 1,
                                  "workDate": "2026-12-01",
                                  "startTime": "09:00",
                                  "endTime": "18:00",
                                  "endDate": "2026-12-01",
                                  "breakMinutes": 60,
                                  "lateNightBreakMinutes": 0,
                                  "attendanceType": "通常勤務",
                                  "workLocationType": "出社",
                                  "remarks": ""
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ErrorMessages.DATA_INTEGRITY_CONFLICT));
    }

    @Test
    void publicLogoutEndpoint_returns204AndDelegatesSessionInvalidation() throws Exception {
        mockMvc.perform(post("/api/auth/logout")
                        .header(AuthInterceptor.CSRF_HEADER_NAME, AuthInterceptor.CSRF_HEADER_VALUE))
                .andExpect(status().isNoContent());

        verify(authService).invalidateCurrentSession();
    }
}
