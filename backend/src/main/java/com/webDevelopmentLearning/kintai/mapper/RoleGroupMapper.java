package com.webDevelopmentLearning.kintai.mapper;

import com.webDevelopmentLearning.kintai.entity.RoleGroup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 権限グループマスタ（{@code role_groups}）への DB アクセスを行う MyBatis Mapper。
 */
@Mapper
public interface RoleGroupMapper {

    /**
     * すべての権限グループを ID 昇順で取得する。
     */
    List<RoleGroup> findAll();

    /**
     * 主キー（ID）で権限グループを1件取得する。
     */
    RoleGroup findById(@Param("id") Long id);

    /**
     * 権限グループコードで1件取得する（重複チェック用）。
     */
    RoleGroup findByCode(@Param("code") String code);

    /**
     * 権限グループ名で1件取得する（重複チェック用）。
     */
    RoleGroup findByName(@Param("name") String name);

    /**
     * 指定した権限グループに所属している社員数をカウントする（削除可否チェック用）。
     */
    int countUsersByRoleGroupId(@Param("roleGroupId") Long roleGroupId);

    /**
     * 権限グループを新規登録する（採番された ID は引数の {@code roleGroup.id} にセットされる）。
     */
    int insert(RoleGroup roleGroup);

    /**
     * 権限グループを更新する。
     */
    int update(RoleGroup roleGroup);

    /**
     * 指定IDの権限グループを削除する。
     */
    int deleteById(@Param("id") Long id);
}
