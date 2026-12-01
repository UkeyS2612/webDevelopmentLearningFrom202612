# KINTAI // シンプル勤務表アプリ

会社の学習用に作成した **Vue 3 + Spring Boot + MyBatis + PostgreSQL** のシンプルな月次勤務表アプリです。

## 構成

- `frontend/`: Vue 3 + TypeScript + Vite
- `backend/`: Spring Boot 3.4 + Gradle + MyBatis + PostgreSQL

## 入力項目

- 日付選択 (`workDate`)
- 開始時刻 (`startTime`) / 終了時刻 (`endTime`)
- 終了日付 (`endDate`) ※翌日退勤ボタン付き
- 休憩時間 (`breakMinutes`) / 深夜休憩 (`lateNightBreakMinutes`)
- 勤怠区分 (`attendanceType`: 通常勤務 / 有給休暇 / 午前半休 / 午後半休 / 休日出勤 / 欠勤)
- 在宅区分 (`workLocationType`: 出社 / 在宅 / 外出)
- 備考 (`remarks`)

---

## ローカル起動手順

### 1. PostgreSQL の準備

ローカルの PostgreSQL に `kintai` データベースを作成してください。

```sql
CREATE DATABASE kintai;
```

接続情報（デフォルト）は `backend/src/main/resources/application.yml` に記載しています。必要に応じて環境に合わせて書き換えてください。
テーブル (`attendance_records`) は起動時に `schema.sql` により自動作成されます。

### 2. バックエンド起動 (Spring Boot + Gradle)

> Java 21 以上が必要です。

```bash
cd backend
gradle bootRun
```

※ IntelliJ IDEA などで `backend/build.gradle` を開いて `KintaiApplication` を実行してもOKです。  
起動後、`http://localhost:8080/api/attendances` で待ち受けます。

### 3. フロントエンド起動 (Vue 3)

```bash
cd frontend
npm install
npm run dev
```

ブラウザで `http://localhost:5173` を開きます。  
（※ バックエンド未起動でも、ブラウザの `localStorage` を使ったローカルプレビューとして画面操作を試せます）
