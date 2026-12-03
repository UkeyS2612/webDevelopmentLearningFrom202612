# KINTAI // シンプル勤務表アプリ

会社の学習用に作成した **Vue 3 + Spring Boot + MyBatis + PostgreSQL** のシンプルな月次勤務表アプリです。

> **Note:** 本 `README.md` や各種ドキュメントを含め、本リポジトリのすべてのソースコードは、制作者の設計・指導のもと AI によって記述されています。

## 画面イメージ

### 月次勤務表（一覧・新規登録）
![月次勤務表（一覧・新規登録）](docs/images/attendance_satohanako.jpg)

### 月次勤務表（編集・削除）
![月次勤務表（編集・削除）](docs/images/attendance.jpg)

| ログイン画面 | サイドメニュー |
| --- | --- |
| ![ログイン画面](docs/images/login.jpg) | ![サイドメニュー](docs/images/sidemenu.jpg) |

## 構成

- `api/openapi.yaml`: OpenAPI 3.0.3 API 仕様書（バックエンド Interface/DTO・フロントエンド TypeScript 型の生成元）
- `frontend/`: Vue 3 + TypeScript + Vite
- `backend/`: Spring Boot 4.2 + Gradle + MyBatis + PostgreSQL

## 入力項目

- 日付選択 (`workDate`)
- 開始時刻 (`startTime`) / 終了時刻 (`endTime`)
- 終了日付 (`endDate`) ※翌日退勤ボタン付き
- 休憩時間 (`breakMinutes`) / 深夜休憩 (`lateNightBreakMinutes`)
- 勤怠区分 (`attendanceType`: 通常勤務 / 有給休暇 / 午前半休 / 午後半休 / 休日出勤 / 欠勤)
- 在宅区分 (`workLocationType`: 出社 / 在宅 / 外出) ※有給休暇・欠勤時は不要
- 備考 (`remarks`)

---

## ローカル起動手順

### 1. PostgreSQL の準備

ローカルの PostgreSQL に `kintai` データベースを作成してください。

```sql
CREATE DATABASE kintai;
```

テーブル（`role_groups` / `users` / `attendance_records`）と初期権限グループはバックエンド起動時に `schema.sql` により自動作成され、初期ユーザー（管理者 `admin` / 一般 `user`、初期パスワード: `pass1234`、およびページネーション確認用デモ社員500名）は社員データが0件の初期環境のみ `UserDataInitializer` によって自動投入されます。

### 2. 設定ファイル (`application.yml`) の作成（初回のみ必須）

`application.yml` はセキュリティのため Git 管理外としています。`application.yml.example` をコピーして作成し、中の `password` をローカルの PostgreSQL に合わせて書き換えてください。

```powershell
# Windows (PowerShell / コマンドプロンプト)
copy backend\src\main\resources\application.yml.example backend\src\main\resources\application.yml
```

```bash
# macOS / Linux
cp backend/src/main/resources/application.yml.example backend/src/main/resources/application.yml
```

### 3. バックエンド起動 (Spring Boot + Gradle Wrapper)

> Java 21 以上が必要です（Gradle 本体の事前インストールは不要です）。  
> Windows で Java 21 が未導入の場合は、PowerShell で以下を実行してインストールし、ターミナルを開き直してください。
>
> ```powershell
> winget install --id EclipseAdoptium.Temurin.21.JDK --accept-package-agreements --accept-source-agreements
> ```

```bash
cd backend
# Windows
.\gradlew.bat bootRun

# macOS / Linux
./gradlew bootRun
```

※ ビルドとテストのみ行う場合は `.\gradlew.bat build`（macOS / Linux は `./gradlew build`）を実行してください。  
※ IntelliJ IDEA などで `backend/build.gradle` を開いて `KintaiApplication` を実行してもOKです。  
起動後、`http://localhost:8080` でバックエンド API を待ち受けます。

### 4. フロントエンド起動 (Vue 3)

```bash
cd frontend
npm install
npm run dev
```

ブラウザで `http://localhost:5173` を開きます。

※ `api/openapi.yaml` を変更した際も、バックエンド（Gradle）およびフロントエンド（`npm run dev` / `npm run build`）の実行時に型・インターフェースが自動で再生成されます（手動実行したい場合は `npm run generate:api`）。

---

## ドキュメント

- Web開発・AI開発が初めての方に向けたやさしい解説: [`BEGINNER_GUIDE.md`](BEGINNER_GUIDE.md)
- 画面・DB・API・業務仕様の詳細: [`SPEC.md`](SPEC.md)
- バックエンド／フロントエンドの自動テスト・運用方針: [`TEST_GUIDE.md`](TEST_GUIDE.md)

---

## ライセンス補足

本リポジトリは [`LICENSE`](LICENSE)（MIT License・英語原文が正式）のもとで公開しています。  
著作権表示と許諾表示を残すことで、学習・職業訓練・商用利用・改変・再配布を自由に行っていただけます（無保証・自己責任でのご利用となります）。
