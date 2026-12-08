# テスト仕様・解説書 (`TEST_GUIDE.md`)

本ドキュメントは、`backend/src/test/java` 配下にあるテストクラスおよび `frontend/src` 配下の自動テストについて、**「何を検証しているか」「なぜその実装・テスト手法を選んでいるか」「どこが効率的か」**、さらに**人間による手動確認に委ねる領域**を解説するガイドです。

---

## 1. テスト全体の方針とアーキテクチャ

### 1.1 単体テスト（`Mockito` / `@WebMvcTest`）と実 DB 結合テストの使い分け
- **高速実行と環境非依存**: 業務ロジックや Web 層は PostgreSQL に依存せず `Mockito` / `@WebMvcTest` を使うことで、数秒で全テストを回せます。
- **レイヤーごとの責務分離**:
  - **Service 単体テスト（5クラス）**: 業務ロジック・バリデーション・暗号化/ハッシュ計算・Excel 生成・排他制御の判定に集中します（DB アクセスである `*Mapper` は `@Mock` で代替）。
  - **Controller 単体テスト（1クラス）**: 純粋な静的メソッド（ファイル名生成）を Spring コンテキストなしで即座に検証します。
  - **Web 層結合テスト（1クラス）**: `@WebMvcTest` + `MockMvc` を使い、HTTP ルーティング・`AuthInterceptor`・`GlobalExceptionHandler`・Jackson シリアライズを実際の Spring MVC 上で検証します。
  - **Mapper DB 結合テスト（1クラス）**: `MapperDbIntegrationTest` で実 PostgreSQL（`@SpringBootTest` + `@Transactional` 自動ロールバック）に接続し、`pgcrypto` 暗号化/復号・HMAC ブラインドインデックス検索・範囲検索・楽観的ロック更新の SQL が正しく通ることを検証します。

### 1.2 テストの実行トリガーと運用方針
- **検証の自動化と実行トリガーの分離**: 本プロジェクトでは、テストの検証ロジック（入力・操作・アサーション）はコードとして自動化されていますが、**「いつ・どのタイミングでテストを実行するか（トリガー）」は人間が判断して起動するオンデマンド運用**としています。
- **Git フックは現在不採用**: `pre-commit` / `pre-push` 等の Git フックによるテスト自動実行は**現在行わない方針**とし、コミットやプッシュのテンポを妨げない形にしています（CI 等も未導入）。※なお、トリガーも含めて完全自動化したい場合の手法として、将来的に Git フックや GitHub Actions 等の CI に組み込むアプローチもあります。
- **実行方法（開発者が手動でトリガー）**:
  - バックエンド（PostgreSQL 起動状態で実行）: `cd backend` のうえ `.\gradlew.bat test`
  - フロントエンド単体テスト: `cd frontend` のうえ `npm test`
  - フロントエンド E2E テスト（バックエンド・PostgreSQL 起動状態で実行、初回のみ `npx playwright install chromium`）: `cd frontend` のうえ `npm run test:e2e`
- コミット前や機能修正後など、任意のタイミングで上記コマンドを実行して回帰がないことを確認します。

---

## 2. テストクラス別解説

### 2.1 `AuthServiceTest`（認証・セッション・アクセス権）
- **対象ファイル**: `backend/src/test/java/.../service/AuthServiceTest.java`
- **検証内容**:
  - `authenticate`: 前後空白のトリムと `BCrypt` パスワード照合の成功／不一致時の `UnauthorizedException`（401）。
  - `requireSessionUser`: セッションにユーザーIDが存在しない場合の `UnauthorizedException`（401）。
  - `requireAdmin`: 一般ユーザー（`canViewAll = false`）による実行時の `ForbiddenException`（403）。
  - `assertCanAccessUser`: 一般ユーザーは本人のみ許可・他人は `403`、管理者は他人も許可されること。
- **なぜこのコードか・効率的な点**:
  - `PasswordEncoder`（`BCryptPasswordEncoder`）と `CryptoHelper` は **`@Spy`** で本物のインスタンスを使うことで、実際に BCrypt のソルト付き照合が通るかまで検証しています。
  - サーブレットコンテナを起動せず、Spring Test 標準の **`MockHttpSession`** を直接渡すことでセッション操作のテストを軽量化しています。

---

### 2.2 `RoleGroupServiceTest`（権限グループマスタ・保護制約）
- **対象ファイル**: `backend/src/test/java/.../service/RoleGroupServiceTest.java`
- **検証内容**:
  - `create`: コードの小文字入力が大文字（例: `manager` → `MANAGER`）へ正規化されて登録されること、コード重複時の `OptimisticLockConflictException`（409）。
  - `update`: システム標準グループ（`ADMIN` / `GENERAL`）を更新しても、コードと `canViewAll` 権限は改変されず名称のみ更新されること。
  - `delete`: 保護対象グループおよび社員に割り当て済みのグループ（`countUsersByRoleGroupId > 0`）は削除拒否（`IllegalArgumentException`）され、未使用のカスタムグループのみ削除されること。
- **なぜこのコードか・効率的な点**:
  - `doAnswer` で MyBatis の `useGeneratedKeys`（INSERT 時の自動採番 ID セット）を再現し、後続の `findById` と自然に繋がるようにしています。
  - `verify(...).update(argThat(...))` で「保護対象フィールドが書き換わっていないこと」をピンポイントで検査しています。

---

### 2.3 `UserServiceTest`（社員マスタ・暗号化検索・ページング）
- **対象ファイル**: `backend/src/test/java/.../service/UserServiceTest.java`
- **検証内容**:
  - `create`: パスワードの BCrypt ハッシュ化、ふりがなひらがなチェック（カタカナ拒否）、`namePrefixHmac` の計算、ログインID重複時の `409 Conflict`（同姓同名は許可）。
  - `findAll`: ひらがな先頭2文字の `HMAC-SHA256` による検索と、ひらがな以外の検索語拒否（`400`）。
  - `findPage`: 総件数とページ番号・サイズから `totalPages` と `OFFSET` が正しく算出されること。
  - `update` / `delete`: 指定項目のみの部分更新（未指定項目やパスワード未変更時の既存維持）、全項目未入力エラー、勤怠データあり社員の削除防止。
- **なぜこのコードか・効率的な点**:
  - `CryptoHelper` を **`@Spy`** にすることで、テストデータ作成時に手計算で HMAC ハッシュを書かずに済み、`cryptoHelper.computePrefixHmac("てす")` と照合する形で暗号化検索の整合性を自動検証しています。

---

### 2.4 `AttendanceSaveServiceTest`（勤怠保存・日跨ぎ検証・楽観ロック）
- **対象ファイル**: `backend/src/test/java/.../service/AttendanceSaveServiceTest.java`
- **検証内容**:
  - `create`: 休憩時間（`0`）と `endDate`（`workDate`）のデフォルト補完、登録後に月次一覧（`findByDateRange`）が返却されること。
  - バリデーション: 同一勤務日の重複登録（`409`）、終了時刻 < 開始時刻（`400`）、翌日退勤（`endDate = 翌日`）の正常許可、存在しない社員IDの拒否（`400`）。
  - `update` / `delete`: 楽観的ロック更新件数 `0` 件時の `OptimisticLockConflictException`（`409`）、正常削除後の月次一覧返却、既削除レコード削除時の `409` 競合。
- **なぜこのコードか・効率的な点**:
  - `@BeforeEach` で共通の有効な `validRecord` を組み立て、さらに全テストで必ずしも使わない `userMapper.findById` のスタブには **`lenient().when(...)`** を使うことで、各テストメソッドが「検証したい差分（1〜3行）だけ」を書き換える簡潔な構造になっています（Mockito の不要スタブ警告も回避）。

---

### 2.5 `AttendanceExportServiceTest`（Excel `.xlsx` 出力・実働集計）
- **対象ファイル**: `backend/src/test/java/.../service/AttendanceExportServiceTest.java`
- **検証内容**:
  - `exportMonthlyExcel`: 生成されたバイト配列を Apache POI の `XSSFWorkbook` で実際に読み戻し、シート名（`2026年12月`）・タイトル行・日次データ行（実働 `8h 00m`）・合計行が正しく出力されていることを検証。
- **なぜこのコードか・効率的な点**:
  - 「バイト列が空でない」だけで終わらせず、メモリ上の `ByteArrayInputStream` から `XSSFWorkbook` を開いてセル単位で値を検証しているため、一時ファイルをディスクに一切作らず高速・クリーンに Excel 出力の品質を保証しています。

---

### 2.6 `AttendanceControllerTest`（エクスポートファイル名生成）
- **対象ファイル**: `backend/src/test/java/.../controller/AttendanceControllerTest.java`
- **検証内容**:
  - `buildExportFilename`: 年月・24時間表記・ミリ秒を含むタイムスタンプ（`kintai_2026-12_20261201174715.123.xlsx`）が正しく整形されること。
- **なぜこのコードか・効率的な点**:
  - コントローラー内で `LocalDateTime.now()` を直接文字列化せず、日時を引数で受け取る `static` メソッドとして切り出しているため、時刻に依存しない再現可能なテストが数ミリ秒で実行できます。

---

### 2.7 `WebAuthAndExceptionTest`（Web 層・インターセプター・例外ハンドラ結合）
- **対象ファイル**: `backend/src/test/java/.../controller/WebAuthAndExceptionTest.java`
- **検証内容**:
  - **認証・認可（`AuthInterceptor`）**:
    - `@Public` な `/api/auth/login` は未ログインでも `200 OK` で通過すること。
    - デフォルト保護された `/api/role-groups` は未ログイン時に `401 Unauthorized` JSON を返すこと。
    - `@RequireAdmin` な `/api/users/page` は一般ユーザーで `403 Forbidden` JSON、管理者で `200 OK` になること。
  - **統一例外ハンドリング（`GlobalExceptionHandler`）**:
    - `OptimisticLockConflictException` → `409 Conflict` JSON
    - `IllegalArgumentException` → `400 Bad Request` JSON
    - `IOException`（`@SneakyThrows` 経由）→ `500 Internal Server Error` JSON（`システムエラーが発生しました。`）
- **なぜこのコードか・効率的な点**:
  - `@SpringBootTest`（アプリ全体＋DB接続を起動）ではなく **`@WebMvcTest` + `@MockitoBean`** を採用することで、Spring MVC のディスパッチャ・OpenAPI 生成 Controller のマッピング・`AuthInterceptor`・`GlobalExceptionHandler`・Jackson JSON 変換だけを最小コストで結合テストしています。

---

### 2.8 `MapperDbIntegrationTest`（実 PostgreSQL・MyBatis SQL 結合テスト）
- **対象ファイル**: `backend/src/test/java/.../mapper/MapperDbIntegrationTest.java`
- **検証内容**:
  - `UserMapper`: `pgp_sym_encrypt` / `pgp_sym_decrypt` による氏名・ふりがなの暗号化登録と復号取得、`HMAC-SHA256` 先頭2文字ブラインドインデックス検索（`findPage` / `countByPrefixHmac`）、`role_groups` との JOIN 結果。
  - `AttendanceMapper`: `findByDateRange` による期間検索と昇順ソート、`workLocationType = null`（有給休暇等）の保存・取得、`updateWithOptimisticLock` で古い `updatedAt` は `0` 件・一致時は `1` 件更新されること、`deleteById` による削除。
- **なぜこのコードか・効率的な点**:
  - `@SpringBootTest` + **`@Transactional`** を付与しているため、テストごとに実 PostgreSQL へ SQL を発行して検証したあと自動でロールバックされ、既存の DB データを一切汚しません。

---

## 3. テストコードで意識している効率化パターンまとめ

| パターン | 採用箇所 | メリット |
| --- | --- | --- |
| **`@Mock` と `@Spy` の使い分け** | `AuthServiceTest`, `UserServiceTest`, `AttendanceExportServiceTest` | DB 依存（Mapper）は `@Mock` で切り離し、純粋計算や暗号化（`CryptoHelper`, `PasswordEncoder`）は `@Spy` で実物テストできる。 |
| **`@BeforeEach` + `lenient()`** | `AttendanceSaveServiceTest` | テストデータ準備の重複を排除し、各テストで変化させたい項目だけを記述できる。 |
| **`doAnswer` / `argThat`** | `UserServiceTest`, `RoleGroupServiceTest`, `AttendanceSaveServiceTest` | DB 採番をシミュレートしつつ、実際に Mapper へ渡されたオブジェクトの中身（ハッシュ値や保護フィールド）を厳密に検証できる。 |
| **時刻引数の外出し** | `AttendanceControllerTest` | `now()` を外から渡せる設計にすることで、モックライブラリなしで決定的なテストが書ける。 |
| **`@WebMvcTest` + `@MockitoBean`** | `WebAuthAndExceptionTest` | DB を起動せずに HTTP リクエスト〜インターセプター〜例外ハンドラの統合動作を高速検証できる。 |
| **`@SpringBootTest` + `@Transactional`** | `MapperDbIntegrationTest` | 実 PostgreSQL に対して `pgcrypto` や楽観ロック SQL をそのまま検証しつつ、テスト後の自動ロールバックで DB をクリーンに保てる。 |

---

## 4. フロントエンド自動テスト（`Vitest`）

フロントエンドは `npm test`（`vitest run`）により、約 1〜2 秒（6ファイル / 27テスト）で自動テストを実行できます。

### 4.1 `attendance.test.ts`（時刻正規化・実働時間計算・表示整形）
- **対象ファイル**: `frontend/src/types/__tests__/attendance.test.ts`（7テスト）
- **検証内容**:
  - `normalizeTime`: `"09:00:00"` → `"09:00"`、`null` / `undefined` → `""`
  - `calcWorkingMinutes`: 通常勤務（`480` 分）、翌日退勤＋深夜休憩（`360` 分）、休憩超過時の `0` 分クランプ、時刻未入力時の `null`
  - `formatMinutesAsHours`: `480` → `"8h 00m"`、`65` → `"1h 05m"`、`null` → `"—"`
- **なぜこのコードか・効率的な点**:
  - Vue コンポーネントから純粋関数として `types/attendance.ts` に切り出してあるため、DOM（`jsdom` 等）や Vue のマウントなしで超高速にテストできます。

### 4.2 `attendanceApi.test.ts`（API クライアント・リクエスト整形・共通エラー検知）
- **対象ファイル**: `frontend/src/api/__tests__/attendanceApi.test.ts`（5テスト）
- **検証内容**:
  - `saveAttendance`（新規）: `POST /api/attendances` で送信され、ボディに `id` / `updatedAt` が含まれないこと（`AttendanceCreatePayload` 準拠）。
  - `saveAttendance`（更新）: `PUT /api/attendances/{id}` で送信され、`updatedAt` が含まれること（`AttendanceUpdatePayload` 準拠）。
  - `deleteAttendance`: `409 Conflict` 受信時に `OptimisticLockError` をスローすること。
  - `fetchUsers`: Vite プロキシ未接続時（非 JSON 500）に `ERROR_MESSAGES.BACKEND_UNREACHABLE` をスローし、認証API以外の `401` で `onUnauthorized` ハンドラが呼ばれること。
- **なぜこのコードか・効率的な点**:
  - `vi.stubGlobal('fetch', ...)` でブラウザの `fetch` API をモックすることで、バックエンドサーバーを起動せずにリクエスト JSON の構造やエラー変換ロジックを確実に検証できます。

### 4.3 `LoginView.test.ts`（ログイン画面テスト）
- **対象ファイル**: `frontend/src/views/__tests__/LoginView.test.ts`（2テスト）
- **検証内容**:
  - ログイン成功時: フォーム入力と送信（`submit`）により `login` API・`handleLoggedIn` が呼ばれ、`router.push({ name: 'attendance' })` へ遷移すること。
  - ログイン失敗時: フォーム内の `.login-error` 要素にエラーメッセージが表示され、画面遷移しないこと。
- **なぜこのコードか・効率的な点**:
  - ファイル先頭の `@vitest-environment jsdom` ディレクティブにより、純粋関数テスト（`attendance.test.ts` 等）の実行速度を落とすことなく、コンポーネントテストのみ `jsdom` 環境で `@vue/test-utils` による描画・DOM操作検証を行っています。

### 4.4 `useAppState.test.ts`・`router/__tests__/index.test.ts`・`AttendanceView.test.ts`
- **対象ファイル**:
  - `frontend/src/composables/__tests__/useAppState.test.ts`（5テスト）: `ensureAuthChecked` の多重リクエスト防止、月移動（年跨ぎ）、サマリー集計、楽観的ロック競合時の再取得、ログアウト時の状態クリア。
  - `frontend/src/router/__tests__/index.test.ts`（4テスト）: 未ログイン時のリダイレクト、一般ユーザーの管理者ルートアクセス拒否、管理者遷移許可、401 ハンドラ発火時の強制ログアウト遷移。
  - `frontend/src/views/attendance/__tests__/AttendanceView.test.ts`（4テスト）: 有給休暇・欠勤選択時の在宅区分無効化、行クリックでの新規/更新・削除モード切替と API 呼び出し、Excel 出力ボタン動作。

### 4.5 Playwright E2E テスト（重要導線の一気通貫検証）
- **対象ファイル**: `frontend/e2e/attendance.spec.ts` / `frontend/playwright.config.ts`
- **検証内容**:
  - 未ログイン時の `/login` リダイレクトおよび誤パスワード入力時のエラー表示。
  - ログイン → 勤怠登録 → ブラウザリロード（F5）によるセッション維持と DB 永続化の再取得確認 → テストデータ削除によるクリーンアップ。
- **実行前提**:
  - PostgreSQL および Spring Boot バックエンド（`http://localhost:8080`）を起動した状態で `npm run test:e2e` を実行します（初回のみ `npx playwright install chromium` が必要）。

---

## 5. 自動化対象外（人間の目視・手動テストで確認する領域）

以下の観点は、自動テストの維持コストに対して費用対効果が低く、最終的な品質判断に人間の感覚が不可欠であるため、**自動テストの対象外とし、人間による手動確認（目視テスト）で担保する方針**としています。

- **画面の見た目・デザイン・レイアウト**: CSS スタイリング、配色・コントラスト、余白・文字切れ・レスポンシブ崩れ、アイコンやバッジの視認性。
- **操作感（UX）・アニメーション**: トースト通知の表示タイミングや違和感のない動き、フォーカス移動や入力のしやすさ。
- **Excel 出力物の視覚的な体裁**: セル幅・罫線・フォント・印刷時の見栄えなど（データ値や計算結果の正確性自体は `AttendanceExportServiceTest` で自動検証済み）。



