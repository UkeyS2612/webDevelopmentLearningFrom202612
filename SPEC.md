# KINTAI 勤務表アプリ 仕様書

## 1. 概要

月次の勤務実績を登録・編集・削除・集計できるシンプルな勤務表 Web アプリケーション。

### 技術スタック

| レイヤー | 技術 |
| --- | --- |
| フロントエンド | Vue 3 (Composition API) / TypeScript / Vite / Lucide Icons |
| バックエンド | Spring Boot 3.4.1 (Java 21) / MyBatis 3.0.4 |
| データベース | PostgreSQL (`attendance_records` テーブル) |

---

## 2. 画面・機能仕様

### 2.1 ヘッダー・サイドメニュー
- **サイドメニュー（ハンバーガーボタン）**: ヘッダー左端のハンバーガーボタンからスライド式のサイドメニューを開閉できる（背景クリック・閉じるボタン・`Esc` キーで閉じる）。メニュー内から月次勤務表・今日へ移動・前月/翌月切替・ユーザー切替・当月サマリー確認が可能。
- **接続状態インジケータ**: バックエンド API 接続成功時は「API接続中」、未起動・通信不可時は「API未接続」を表示する。
- **月切替**: 前月 (`<`) / 翌月 (`>`) ボタン、および「今日」ボタンで表示対象年月を切り替える。
- **ユーザー切替**: ヘッダー右端のプルダウンで対象ユーザー（初期データ: `管理太郎`、`一般花子`）を切り替え、ユーザーごとの月次勤務表を表示・登録する。

### 2.2 月次 KPI サマリー
表示中の月次データから以下を自動集計する。
- **出勤日数**: `attendanceType` が `欠勤`・`有給休暇` 以外の登録件数
- **総実働時間**: 各レコードの実働時間の合計（`Xh YYm` 形式）
- **在宅勤務**: `workLocationType` が `在宅` かつ `attendanceType` が `有給休暇` 以外の件数
- **休暇・半休**: `attendanceType` が `有給休暇`・`午前半休`・`午後半休` の件数

### 2.3 勤怠入力フォーム
- **クイックプリセット**:
  - 通常出社（`09:00` - `18:00` / 休憩 `60` 分 / `通常勤務` / `出社`）
  - 在宅勤務（`09:00` - `18:00` / 休憩 `60` 分 / `通常勤務` / `在宅`）
  - 有給休暇（時刻なし / 休憩 `0` 分 / `有給休暇` / `出社`）
- **入力項目**:
  - 勤務日 (`workDate`) ※別月の日付を指定すると対象月を自動切替して該当日のデータを読み込む
  - 開始時刻 (`startTime`) / 終了時刻 (`endTime`)
  - 終了日付 (`endDate`) ※「翌日退勤」トグルで `workDate + 1日` を切り替え可能
  - 休憩時間 (`breakMinutes`) / 深夜休憩時間 (`lateNightBreakMinutes`)
  - 勤怠区分 (`attendanceType`): `通常勤務` / `有給休暇` / `午前半休` / `午後半休` / `休日出勤` / `欠勤`
  - 在宅区分 (`workLocationType`): `出社` / `在宅` / `外出`
  - 備考 (`remarks`)
- **登録・更新・削除**:
  - 選択日のレコードが存在しない場合は新規登録 (`POST`)、存在する場合は更新 (`PUT`)・削除 (`DELETE`) を行う。
  - 操作結果はトースト通知で表示する。

### 2.4 エラーハンドリング
- バックエンド未起動や通信エラー、またはサーバーが HTTP エラー（4xx / 5xx）を返した場合は `localStorage` 等へ保存せず、エラートーストを表示して登録・更新・削除を完了扱いにしない。

---

## 3. データベース仕様

起動時に `backend/src/main/resources/schema.sql` により作成される（`spring.sql.init.mode: always`）。

### `users` テーブル

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | 主キー |
| `name` | `VARCHAR(100)` | `NOT NULL UNIQUE` | ユーザー名（初期値: `管理太郎`, `一般花子`） |
| `created_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 作成日時 |

### `attendance_records` テーブル

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | 主キー |
| `user_id` | `BIGINT` | `NOT NULL REFERENCES users(id)` | ユーザーID（`user_id, work_date` で一意） |
| `work_date` | `DATE` | `NOT NULL` | 勤務日（ユーザーごとに1日1レコード） |
| `start_time` | `TIME` | `NULL` 可 | 開始時刻 |
| `end_time` | `TIME` | `NULL` 可 | 終了時刻 |
| `end_date` | `DATE` | `NULL` 可 | 終了日付（未指定時は `work_date`） |
| `break_minutes` | `INTEGER` | `NOT NULL DEFAULT 0` | 休憩時間（分） |
| `late_night_break_minutes` | `INTEGER` | `NOT NULL DEFAULT 0` | 深夜休憩時間（分） |
| `attendance_type` | `VARCHAR(30)` | `NOT NULL` | 勤怠区分 |
| `work_location_type` | `VARCHAR(30)` | `NOT NULL` | 在宅区分 |
| `remarks` | `TEXT` | `NULL` 可 | 備考 |
| `created_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 作成日時 |
| `updated_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 更新日時（楽観的排他キー） |

---

## 4. API 仕様

ベースパス: `/api/attendances`

| メソッド | パス | 説明 | ステータスコード |
| --- | --- | --- | --- |
| `GET` | `/api/users` | ユーザー一覧を `id` 昇順で取得 | `200 OK` |
| `GET` | `/api/attendances?userId={userId}&year={year}&month={month}` | 指定ユーザー・年月の勤怠一覧を `work_date` 昇順で取得 | `200 OK` |
| `POST` | `/api/attendances` | 勤怠を新規登録 | `200 OK` / `400 Bad Request` / `409 Conflict` |
| `PUT` | `/api/attendances/{id}` | 勤怠を更新（楽観的排他制御あり） | `200 OK` / `400 Bad Request` / `409 Conflict` |
| `DELETE` | `/api/attendances/{id}` | 指定 ID の勤怠を削除 | `204 No Content` |

---

## 5. ビジネスロジック・バリデーション・排他制御

### 5.1 実働時間計算（フロントエンド）
- `startTime` と `endTime` の両方が存在する場合のみ算出する（片方でも欠けている場合は `null` / `—`）。
- 開始日時 `workDate + startTime` から終了日時 `(endDate || workDate) + endTime` までの分数から、`breakMinutes + lateNightBreakMinutes` を差し引き、最小 `0` 分とする。

### 5.2 入力値の正規化とバリデーション（バックエンド）
- `breakMinutes`・`lateNightBreakMinutes` が `null` の場合は `0`、`endDate` が `null` の場合は `workDate` で補完する。
- 以下の不正入力は `400 Bad Request`（`{ "message": "..." }`）を返す：
  - `workDate` が未指定
  - `attendanceType` / `workLocationType` が許可値以外
  - `breakMinutes` または `lateNightBreakMinutes` が `0` 未満
  - `endDate` が `workDate` より前
  - `startTime` と `endTime` が両方指定されていて、`endDate + endTime` が `workDate + startTime` より前

### 5.3 楽観的排他制御
- **登録時 (`POST`)**: 同一 `workDate` が既に存在する場合は `409 Conflict` を返す。
- **更新時 (`PUT`)**: リクエストの `updatedAt` が必須（未指定は `400 Bad Request`）。`WHERE id = #{id} AND updated_at = #{updatedAt}` で更新し、更新件数が `0` 件の場合は他操作による更新・削除とみなし `409 Conflict` を返す。
