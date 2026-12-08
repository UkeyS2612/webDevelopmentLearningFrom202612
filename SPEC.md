# KINTAI 勤務表アプリ 仕様書

## 1. 概要

月次の勤務実績を登録・編集・削除・集計できるシンプルな勤務表 Web アプリケーション。

### 技術スタック

| レイヤー | 技術 |
| --- | --- |
| API 仕様（スキーマ） | OpenAPI 3.0.3 (`api/openapi.yaml`) / `openapi-generator` / `openapi-typescript` |
| フロントエンド | Vue 3 (Composition API) / Vue Router 4 / TypeScript / Vite / Lucide Icons |
| バックエンド | Spring Boot 4.2.0 (Java 21) / MyBatis 4.0.1 / Apache POI 5.3.0 |
| データベース | PostgreSQL (`role_groups` / `users` / `attendance_records` テーブル) |

---

## 2. 画面・機能仕様

### 2.0 ログイン画面
- 未ログイン時（`GET /api/auth/me` が `401 Unauthorized`）はログイン画面（`LoginView.vue`）を表示する。
- `loginId` と `password` を入力して `POST /api/auth/login` で認証し、成功時にセッションを確立して勤務表画面へ遷移する（初期アカウント: 管理者 `admin` / 一般 `user`、初期パスワード: `pass1234`）。
- ヘッダーおよびサイドメニューから `POST /api/auth/logout` でログアウトできる。

### 2.1 ヘッダー・サイドメニュー
- **サイドメニュー（ハンバーガーボタン）**: ヘッダー左端のハンバーガーボタンからスライド式のサイドメニューを開閉できる（背景クリック・閉じるボタン・`Esc` キーで閉じる）。
  - 管理者（`canViewAll = true`）は「月次勤務表」、大項目「ユーザー管理（ユーザー一覧・ユーザー登録）」が利用できる。
  - 一般（`canViewAll = false`）は「月次勤務表」「今月・今日へ移動」「前月・翌月切替」「ログアウト」のみ表示される。
- **接続状態インジケータ**: バックエンド API 接続成功時は「API接続中」、未起動・通信不可時は「API未接続」を表示する。
- **月切替**: 前月 (`<`) / 翌月 (`>`) ボタン、および「今日」ボタンで表示対象年月を切り替える。
- **ユーザー表示 / 切替**: 管理者（`canViewAll = true`）にはヘッダー右端にユーザー切替プルダウンを表示し、一般（`canViewAll = false`）にはプルダウンを出さず本人名のテキストバッジのみを表示する。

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
  - 有給休暇（時刻なし / 休憩 `0` 分 / `有給休暇` / 在宅区分なし）
- **入力項目**:
  - 勤務日 (`workDate`) ※別月の日付を指定すると対象月を自動切替して該当日のデータを読み込む
  - 開始時刻 (`startTime`) / 終了時刻 (`endTime`)
  - 終了日付 (`endDate`) ※「翌日退勤」トグルで `workDate + 1日` を切り替え可能
  - 休憩時間 (`breakMinutes`) / 深夜休憩時間 (`lateNightBreakMinutes`)
  - 勤怠区分 (`attendanceType`): `通常勤務` / `有給休暇` / `午前半休` / `午後半休` / `休日出勤` / `欠勤`
  - 在宅区分 (`workLocationType`): `出社` / `在宅` / `外出`（有給休暇・欠勤時は不要・UI上で無効化）
  - 備考 (`remarks`)
- **登録・更新・削除**:
  - 選択日のレコードが存在しない場合は新規登録 (`POST`)、存在する場合は更新 (`PUT`)・削除 (`DELETE`) を行う。
  - 操作結果はトースト通知で表示する。

### 2.4 ユーザー管理画面群（管理者のみ）
- **ユーザー一覧 (`UserListView.vue`)**: ひらがな先頭2文字による HMAC ブラインドインデックス検索（`GET /api/users/page?page=...&size=...&prefix=...`）および `LIMIT / OFFSET` ページネーション（表示中の1ページ分のみ取得）、ヘッダー右の「ユーザー登録」ボタン、各行の「変更」「削除」ボタンからの画面遷移を行える。
- **ユーザー登録 (`UserCreateView.vue`)**: 新規ユーザー（氏名・ふりがな（ひらがな）・ログインID・権限グループ・パスワード）を登録する（パスワード欄下に「注意：登録後はパスワードを確認することはできません」を赤字で表示）。
- **ユーザー修正 (`UserEditView.vue`)**: 左側に「修正前」、右側に「修正後」を並べ、修正後に入力された項目のみを部分更新（`PATCH /api/users/{id}`）する。
- **ユーザー削除 (`UserDeleteView.vue`)**: 削除対象の内容を確認した上で削除する（最後の1名・勤怠データが存在するユーザーは削除不可）。

---

## 3. データベース仕様

起動時に `backend/src/main/resources/schema.sql` によりテーブルと初期権限グループ（`ADMIN` / `GENERAL`）が作成され（`spring.sql.init.mode: always`）、初期ユーザー（`admin` / `user` / デモ社員500名）は `users` テーブルが0件の場合のみ起動時に `UserDataInitializer` によって投入される。

### `role_groups` テーブル

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | 主キー |
| `code` | `VARCHAR(30)` | `NOT NULL UNIQUE` | 権限コード（初期値: `ADMIN`, `GENERAL`） |
| `name` | `VARCHAR(50)` | `NOT NULL UNIQUE` | 権限グループ名（初期値: `管理者`, `一般`） |
| `can_view_all` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | 全社員の勤務表・マスター閲覧/管理可否 |
| `created_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 作成日時 |

### `users` テーブル

| カラム名 | 型 | 制約 | 説明 |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | 主キー |
| `name_encrypted` | `BYTEA` | `NOT NULL` | `pgcrypto` (`pgp_sym_encrypt`) で暗号化した氏名（初期値: `管理 太郎`, `一般 花子`） |
| `name_kana_encrypted` | `BYTEA` | `NOT NULL` | `pgcrypto` (`pgp_sym_encrypt`) で暗号化したふりがな（初期値: `かんりたろう`, `いっぱんはなこ`） |
| `name_prefix_hmac` | `VARCHAR(64)` | `NOT NULL` | ふりがな先頭2文字の `HMAC-SHA256`（ブラインドインデックス検索用） |
| `login_id` | `VARCHAR(100)` | `NOT NULL UNIQUE` | ログインID（初期値: `admin`, `user`） |
| `password_hash` | `VARCHAR(255)` | `NULL` 可 | BCrypt ハッシュ化パスワード（初期値 `pass1234`） |
| `role_group_id` | `BIGINT` | `NOT NULL REFERENCES role_groups(id)` | 権限グループID（`admin`: `ADMIN`, `user`: `GENERAL`） |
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
| `work_location_type` | `VARCHAR(30)` | `NULL` 可 | 在宅区分（有給休暇・欠勤時は `NULL`） |
| `remarks` | `TEXT` | `NULL` 可 | 備考 |
| `created_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 作成日時 |
| `updated_at` | `TIMESTAMP` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 更新日時（楽観的排他キー） |

---

## 4. API 仕様

> **API 仕様の唯一の正（Single Source of Truth）**: [`api/openapi.yaml`](api/openapi.yaml)  
> 本アプリは OpenAPI スキーマ駆動開発（Contract-First）を採用しており、バックエンドの API インターフェース／DTO は Gradle (`openApiGenerate`)、フロントエンドの TypeScript 型定義は `npm run dev` / `npm run build`（内部で `npm run generate:api` を自動実行）によって `api/openapi.yaml` から自動生成される。

| メソッド | パス | 説明 | ステータスコード |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | ログインID・パスワードで認証しセッション確立 | `200 OK` / `401 Unauthorized` |
| `GET` | `/api/auth/me` | ログイン中ユーザー情報取得 | `200 OK` / `401 Unauthorized` |
| `POST` | `/api/auth/logout` | セッション破棄 | `204 No Content` |
| `GET` | `/api/users` | 社員一覧を `id` 昇順で取得（管理者は全件、一般は本人のみ） | `200 OK` |
| `GET` | `/api/users/page?page={page}&size={size}&prefix={prefix}` | `LIMIT / OFFSET` による社員ページネーション取得（管理者のみ） | `200 OK` / `400 Bad Request` / `403 Forbidden` |
| `POST` | `/api/users` | 社員を新規登録（管理者のみ） | `200 OK` / `400 Bad Request` / `403 Forbidden` / `409 Conflict` |
| `PUT` / `PATCH` | `/api/users/{id}` | 社員情報を更新（入力項目のみ部分更新可、管理者のみ） | `200 OK` / `400 Bad Request` / `403 Forbidden` / `404 Not Found` / `409 Conflict` |
| `DELETE` | `/api/users/{id}` | 社員を削除（勤怠あり・最後1名は不可、管理者のみ） | `204 No Content` / `400 Bad Request` / `403 Forbidden` / `404 Not Found` |
| `GET` | `/api/role-groups` | 権限グループ一覧を取得（ユーザー登録・修正時の選択用） | `200 OK` |
| `POST` | `/api/role-groups` | 権限グループを新規作成（管理者のみ・API のみ提供） | `200 OK` / `400 Bad Request` / `403 Forbidden` / `409 Conflict` |
| `PUT` | `/api/role-groups/{id}` | 権限グループを更新（管理者のみ・API のみ提供） | `200 OK` / `400 Bad Request` / `403 Forbidden` / `404 Not Found` / `409 Conflict` |
| `DELETE` | `/api/role-groups/{id}` | 権限グループを削除（初期グループ・使用中は不可、管理者のみ・API のみ提供） | `204 No Content` / `400 Bad Request` / `403 Forbidden` / `404 Not Found` |
| `GET` | `/api/attendances?userId={userId}&year={year}&month={month}` | 指定ユーザー・年月の勤怠一覧を `work_date` 昇順で取得 | `200 OK` |
| `GET` | `/api/attendances/export?userId={userId}&year={year}&month={month}` | 指定ユーザー・年月の勤怠表を `.xlsx`（Apache POI、`kintai_YYYY-MM_yyyyMMddHHmmss.SSS.xlsx`）でダウンロード | `200 OK` / `403 Forbidden` |
| `POST` | `/api/attendances` | 勤怠を新規登録し、登録後の対象月の最新一覧を返却 | `200 OK` / `400 Bad Request` / `409 Conflict` |
| `PUT` | `/api/attendances/{id}` | 勤怠を更新（楽観的排他制御あり）し、更新後の対象月の最新一覧を返却 | `200 OK` / `400 Bad Request` / `409 Conflict` |
| `DELETE` | `/api/attendances/{id}` | 指定 ID の勤怠を削除し、削除後の対象月の最新一覧を返却 | `200 OK` / `409 Conflict` |

---

## 5. ビジネスロジック・バリデーション・排他制御

### 5.1 実働時間計算（フロントエンド）
- `startTime` と `endTime` の両方が存在する場合のみ算出する（片方でも欠けている場合は `null` / `—`）。
- 開始日時 `workDate + startTime` から終了日時 `(endDate || workDate) + endTime` までの分数から、`breakMinutes + lateNightBreakMinutes` を差し引き、最小 `0` 分とする。

### 5.2 入力値の正規化とバリデーション（バックエンド）
- `breakMinutes`・`lateNightBreakMinutes` が `null` の場合は `0`、`endDate` が `null` の場合は `workDate` で補完する。
- `attendanceType` が `有給休暇` または `欠勤` の場合は `workLocationType` を `null` へ正規化する。
- 以下の不正入力は `400 Bad Request`（`{ "message": "..." }`）を返す：
  - `workDate` が未指定
  - `attendanceType` が許可値以外
  - `有給休暇`・`欠勤` 以外の勤怠区分で `workLocationType` が許可値以外
  - `breakMinutes` または `lateNightBreakMinutes` が `0` 未満
  - `endDate` が `workDate` より前
  - `startTime` と `endTime` が両方指定されていて、`endDate + endTime` が `workDate + startTime` より前

#### 設計方針メモ：あえてバリデーションを共通化・Bean Validation 化していない理由
- **軽量アプリのため過剰な共通化（抽象化）を避けている**: 共通化は複数の処理を同じ概念で結合させる行為でもあるため、本アプリのような軽量規模で汎用バリデータ等へ切り出すと、かえって見通しが悪くなる。各 Service 内に明示的に記述することで、処理を読むだけで仕様をそのまま追える可読性を優先している。
- **Bean Validation (`@Valid`) を採用していない理由**: `PATCH` による部分更新（未指定項目は `null`）や、「有給休暇・欠勤時は在宅区分を `null` 許容する」といった条件付きルールはアノテーション表現が煩雑になりやすく、またフレームワークの裏側で検証が走るため「どこでチェックが実行されているか」がコード上で直感的に追いにくくなるため、Service 層での明示的チェックを採用している。
- **大規模化時の拡張方針**: 今後画面数・API 数が増えて定型的な入力チェックが多数重複する規模へ拡張する場合は、その段階で共通バリデーションヘルパーへの切り出しや Bean Validation の併用を検討する。

### 5.3 楽観的排他制御
- **登録時 (`POST`)**: 同一 `workDate` が既に存在する場合は `409 Conflict` を返す。
- **更新時 (`PUT`)**: リクエストの `updatedAt` が必須（未指定は `400 Bad Request`）。`WHERE id = #{id} AND user_id = #{userId} AND updated_at = #{updatedAt}` で更新し、更新件数が `0` 件の場合は他操作による更新・削除とみなし `409 Conflict` を返す。
- **削除時 (`DELETE`)**: 対象レコードが既に別操作で削除済みの場合は `409 Conflict` を返す。

---

## 6. Web 公開・本番運用（AWS）に向けた推奨構成メモ

本アプリは学習・ローカル検証用の最小構成として実装されている。インターネット公開や実務運用へ移行する場合は、以下の構成へ拡張することを推奨する。

### 6.1 ホスティング・ネットワーク構成
- **フロントエンド**: Vue ビルド成果物（静的ファイル）を **Amazon S3 ＋ Amazon CloudFront** で配信する。
- **バックエンド**: Spring Boot アプリケーションは OS 管理不要の **AWS ECS Fargate** 上で稼働させる（CloudFront 配下に S3 とバックエンドを並べて同一オリジン構成とするのが望ましい）。
- **データベース**: PostgreSQL は **Amazon RDS** または **Amazon Aurora PostgreSQL**（負荷変動に応じたスケールがしやすい Aurora Serverless v2 も有力。いずれもプライベートサブネット配置・パブリックアクセス不可）で運用する。
- **接続先 URL の隠蔽**: **Amazon Route 53 プライベートホストゾーン** に内部向けホスト名を定義し、VPC 内のみで名前解決を行うことで、DB エンドポイント等を外部公開・コードへ直接記載しない構成とする。
- **同一オリジン構成と CORS 開放の回避**: 本番では CloudFront 配下（例：`/` を S3、`/api/*` を ECS Fargate）でルーティングして同一オリジンに揃えることで、バックエンド側で `CORS *` のような過剰な許可設定を開放せずに済み、`HttpOnly` / `Secure` / `SameSite` Cookie によるセッション・BFF 認証をそのまま安全に機能させられる（ローカル開発時は Vite のプロキシ設定で同様の同一オリジン環境を再現している）。

### 6.2 認証・認可・ユーザー利用可否判定（Cognito Hosted UI × BFF）
- **パスワード管理の完全委譲**: パスワード認証・パスワード管理はアプリ側で持たず、**Amazon Cognito Hosted UI** へ委譲する（本番移行時は現在の `users.password_hash` カラムは不要となる）。
- **Authorization Code Flow ＋ `HttpOnly` Cookie（BFF パターン）**:
  - ブラウザは Cognito Hosted UI でログイン後、**認可コード（Authorization Code）** 付きでバックエンドへリダイレクトする。
  - バックエンドが Cognito トークンエンドポイントと通信して JWT（Access / ID / Refresh Token）へ引き換え、ブラウザには **`HttpOnly` / `Secure` / `SameSite` Cookie** として返却する（JavaScript からトークンを直接参照・延長させない）。
- **CSRF 対策の併用（多層防御）**:
  - Cookie ベースの BFF 認証では `SameSite` 属性に加えて、状態変更リクエスト（`POST` / `PUT` / `PATCH` / `DELETE`）に対する **CSRF トークン検証**（例：Double Submit Cookie パターンや Spring Security による `X-XSRF-TOKEN` ヘッダ検証等）を併用し、クロスサイトリクエストフォージェリを多層で防止する。
- **毎リクエスト時の共通 JWT 検証と利用可否判定**:
  - バックエンド共通のインターセプター／フィルタで、**すべての保護対象 API リクエストごとに** JWT の署名・有効期限検証、必要に応じたトークン延長（リフレッシュ）、およびアプリ側 DB を参照したユーザー利用可否判定を行う。
  - **現在の `users` テーブルとの差分**: 現時点の `users` テーブルには最小構成のため利用可否フラグ（例: `is_active`）や Cognito の不変ユーザーID（`sub`）カラムを設けていない。本番運用時はこれらを追加し、Cognito 上で認証済みであってもアプリ側 DB で無効化されているユーザーは API 側で確実に遮断（`403 Forbidden` 等）する。

### 6.3 秘密情報・鍵管理（パスワードレス＆非平文注入）
- **IAM データベース認証（RDS / Aurora）**: DB 接続用の静的パスワードを持たず、ECS Fargate のタスクロール（IAM）を用いて一時認証トークンを発行して RDS / Aurora へ認可・接続する。
- **平文注入の回避と AWS KMS の活用**: Secrets Manager 等に秘密情報を保管しても、コンテナの環境変数へ注入した時点では平文として扱われるリスクが残る。そのため、DB パスワードを IAM 認証で排除するのに加え、現在の `CryptoHelper`（氏名暗号化・HMAC 計算）相当の鍵管理・暗号処理も、平文鍵の環境変数注入を避けて **AWS KMS**（エンベロープ暗号化や KMS API による暗号化・復号 / `GenerateMac` 等）へ移行することを推奨する。
