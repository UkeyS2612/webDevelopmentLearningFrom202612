package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.AttendanceRecord;
import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import com.webDevelopmentLearning.kintai.entity.User;
import com.webDevelopmentLearning.kintai.util.CryptoHelper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 実 PostgreSQL + MyBatis XML マッパーの主要 SQL（暗号化検索・範囲検索・楽観的ロック）を検証する結合テスト。
 * {@link Transactional} により各テスト終了時に自動ロールバックされ、DB データを汚さない。
 */
@SpringBootTest
@Transactional
class MapperDbIntegrationTest {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private RoleGroupMapper roleGroupMapper;

    @Autowired
    private AttendanceMapper attendanceMapper;

    @Autowired
    private CryptoHelper cryptoHelper;

    @Test
    void userMapper_encryptsDecryptsAndSearchesByPrefixHmac() {
        RoleGroup general = roleGroupMapper.findByCode("GENERAL");
        assertNotNull(general);

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String uniqueName = "結合 テスト" + suffix;
        String uniqueKana = "けつごうてすと" + suffix;

        User user = new User();
        user.setName(uniqueName);
        user.setNameKana(uniqueKana);
        user.setNamePrefixHmac(cryptoHelper.computePrefixHmac(uniqueKana));
        user.setLoginId("it_user_" + suffix);
        user.setPasswordHash("dummy_hash");
        user.setRoleGroupId(general.getId());

        int inserted = userMapper.insert(user, cryptoHelper.getCryptoKey());
        assertEquals(1, inserted);
        assertNotNull(user.getId());

        // 同姓同名の別ユーザー（ログインIDのみ異なる）も登録できることを確認
        User sameNameUser = new User();
        sameNameUser.setName(uniqueName);
        sameNameUser.setNameKana(uniqueKana);
        sameNameUser.setNamePrefixHmac(cryptoHelper.computePrefixHmac(uniqueKana));
        sameNameUser.setLoginId("it_user_same_name_" + suffix);
        sameNameUser.setPasswordHash("dummy_hash");
        sameNameUser.setRoleGroupId(general.getId());
        assertEquals(1, userMapper.insert(sameNameUser, cryptoHelper.getCryptoKey()));
        assertNotNull(sameNameUser.getId());

        User found = userMapper.findById(user.getId(), cryptoHelper.getCryptoKey());
        assertNotNull(found);
        assertEquals(uniqueName, found.getName());
        assertEquals(uniqueKana, found.getNameKana());
        assertEquals("GENERAL", found.getRoleGroupCode());

        String prefixHmac = cryptoHelper.computePrefixHmac("けつ");
        List<User> page = userMapper.findPage(prefixHmac, 20, 0, cryptoHelper.getCryptoKey());
        assertTrue(page.stream().anyMatch(u -> u.getId().equals(user.getId())));
        assertTrue(userMapper.countByPrefixHmac(prefixHmac) >= 1);
    }

    @Test
    void attendanceMapper_dateRangeSearchAndOptimisticLockUpdateWorkOnRealDb() {
        RoleGroup general = roleGroupMapper.findByCode("GENERAL");
        assertNotNull(general);

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setName("勤怠 検証" + suffix);
        user.setNameKana("きんたいけんしょう" + suffix);
        user.setNamePrefixHmac(cryptoHelper.computePrefixHmac(user.getNameKana()));
        user.setLoginId("it_kintai_" + suffix);
        user.setPasswordHash("dummy_hash");
        user.setRoleGroupId(general.getId());
        userMapper.insert(user, cryptoHelper.getCryptoKey());

        AttendanceRecord workDay = new AttendanceRecord();
        workDay.setUserId(user.getId());
        workDay.setWorkDate(LocalDate.of(2026, 12, 10));
        workDay.setStartTime(LocalTime.of(9, 0));
        workDay.setEndTime(LocalTime.of(18, 0));
        workDay.setEndDate(LocalDate.of(2026, 12, 10));
        workDay.setBreakMinutes(60);
        workDay.setLateNightBreakMinutes(0);
        workDay.setAttendanceType("通常勤務");
        workDay.setWorkLocationType("出社");
        workDay.setRemarks("DB結合テスト");
        assertEquals(1, attendanceMapper.insert(workDay));

        AttendanceRecord paidLeave = new AttendanceRecord();
        paidLeave.setUserId(user.getId());
        paidLeave.setWorkDate(LocalDate.of(2026, 12, 11));
        paidLeave.setEndDate(LocalDate.of(2026, 12, 11));
        paidLeave.setBreakMinutes(0);
        paidLeave.setLateNightBreakMinutes(0);
        paidLeave.setAttendanceType("有給休暇");
        paidLeave.setWorkLocationType(null);
        assertEquals(1, attendanceMapper.insert(paidLeave));

        List<AttendanceRecord> monthly = attendanceMapper.findByDateRange(
                user.getId(),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31)
        );
        assertEquals(2, monthly.size());
        assertEquals(LocalDate.of(2026, 12, 10), monthly.get(0).getWorkDate());
        assertNull(monthly.get(1).getWorkLocationType());

        AttendanceRecord saved = attendanceMapper.findById(workDay.getId());
        assertNotNull(saved);
        LocalDateTime currentUpdatedAt = saved.getUpdatedAt();
        assertNotNull(currentUpdatedAt);

        // 楽観ロック：古い updatedAt では更新件数 0 件になること
        saved.setUpdatedAt(currentUpdatedAt.minusSeconds(1));
        saved.setRemarks("競合テスト");
        assertEquals(0, attendanceMapper.updateWithOptimisticLock(saved));

        // 楽観ロック：最新の updatedAt では 1 件更新されること
        saved.setUpdatedAt(currentUpdatedAt);
        saved.setWorkLocationType("在宅");
        assertEquals(1, attendanceMapper.updateWithOptimisticLock(saved));

        AttendanceRecord updated = attendanceMapper.findById(workDay.getId());
        assertEquals("在宅", updated.getWorkLocationType());
        assertEquals("競合テスト", updated.getRemarks());

        assertEquals(1, attendanceMapper.deleteById(workDay.getId()));
        assertNull(attendanceMapper.findById(workDay.getId()));
    }
}
