package com.webDevelopmentLearning.kintai.dto;

import com.webDevelopmentLearning.kintai.entity.User;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 社員一覧のページネーション検索結果を返すレスポンスDTO。
 */
@Data
@AllArgsConstructor
public class UserPageResponse {
    /** 現在ページに該当する社員リスト */
    private List<User> items;
    /** 検索条件に一致した総件数 */
    private long total;
    /** 現在のページ番号（1始まり） */
    private int page;
    /** 1ページあたりの表示件数 */
    private int size;
    /** 総ページ数 */
    private int totalPages;
}
