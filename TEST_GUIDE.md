# バックエンド テスト仕様・解説書 (`TEST_GUIDE.md`)

本ドキュメントは、`backend/src/test/java` 配下にある全7つのテストクラスについて、**「何を検証しているか」「なぜその実装・テスト手法を選んでいるか」「どこが効率的か」**を解説するガイドです。

---

## 1. テスト全体の方針とアーキテクチャ

### 1.1 なぜ実 DB（PostgreSQL）を使わず `Mockito` / `@WebMvcTest` を使うのか
- **高速実行と環境非依存**: PostgreSQL の起動状態やテストデータの初期状態に左右されず、ローカルで `./gradlew test` を実行するだけで **数秒〜十数秒で全テストが完了** します。特定の CI サービスに依存せず、手元で何度でも回せることを重視しています。
- **レイヤーごとの責務分離**:
  - **Service 単体テスト（5クラス）**: 業務ロジック・バリデーション・暗号化/ハッシュ計算・Excel 生成・排他制御の判定に集中します（DB アクセスである `*Mapper` は `@Mock` で代替）。
  - **Controller 単体テスト（1クラス）**: 純粋な静的メソッド（ファイル名生成）を Spring コンテキストなしで即座に検証します。
  - **Web 層結合テスト（1クラス）**: `@WebMvcTest` + `MockMvc` を使い、HTTP ルーティング・`AuthInterceptor`・`GlobalExceptionHandler`・Jackson シリアライズを実際の Spring MVC 上で検証します。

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
  - `create`: パスワードの BCrypt ハッシュ化、ふりがなひらがなチェック（カタカナ拒否）、`nameHmac` / `namePrefixHmac` の計算、ログインID重複時の `409 Conflict`。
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

## 3. テストコードで意識している効率化パターンまとめ

| パターン | 採用箇所 | メリット |
| --- | --- | --- |
| **`@Mock` と `@Spy` の使い分け** | `AuthServiceTest`, `UserServiceTest`, `AttendanceExportServiceTest` | DB 依存（Mapper）は `@Mock` で切り離し、純粋計算や暗号化（`CryptoHelper`, `PasswordEncoder`）は `@Spy` で実物テストできる。 |
| **`@BeforeEach` + `lenient()`** | `AttendanceSaveServiceTest` | テストデータ準備の重複を排除し、各テストで変化させたい項目だけを記述できる。 |
| **`doAnswer` / `argThat`** | `UserServiceTest`, `RoleGroupServiceTest`, `AttendanceSaveServiceTest` | DB 採番をシミュレートしつつ、実際に Mapper へ渡されたオブジェクトの中身（ハッシュ値や保護フィールド）を厳密に検証できる。 |
| **時刻引数の外出し** | `AttendanceControllerTest` | `now()` を外から渡せる設計にすることで、モックライブラリなしで決定的なテストが書ける。 |
| **`@WebMvcTest` + `@MockitoBean`** | `WebAuthAndExceptionTest` | DB を起動せずに HTTP リクエスト〜インターセプター〜例外ハンドラの統合動作を高速検証できる。 |

---

## 4. フロントエンド自動テスト（`Vitest`）

フロントエンドは `npm test`（`vitest run`）により、Node.js 上で約 200ms で自動テストを実行できます。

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

### 4.3 `LoginView.test.ts`（Vue コンポーネント単体テスト）
- **対象ファイル**: `frontend/src/components/__tests__/LoginView.test.ts`（2テスト）
- **検証内容**:
  - ログイン成功時: フォーム入力と送信（`submit`）により `login` API・`handleLoggedIn` が呼ばれ、`router.push({ name: 'attendance' })` へ遷移すること。
  - ログイン失敗時: フォーム内の `.login-error` 要素にエラーメッセージが表示され、画面遷移しないこと。
- **なぜこのコードか・効率的な点**:
  - ファイル先頭の `@vitest-environment jsdom` ディレクティブにより、純粋関数テスト（`attendance.test.ts` 等）の実行速度を落とすことなく、コンポーネントテストのみ `jsdom` 環境で `@vue/test-utils` による描画・DOM操作検証を行っています。


