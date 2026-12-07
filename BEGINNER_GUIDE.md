# KINTAI はじめての Web・AI 開発ガイド

このドキュメントは、**「Web アプリがどんな仕組みで動いているのか知りたい方」** や **「AI にコードを書いてもらったけれど、全体像や直し方がよく分からない方」** に向けて、勤務表アプリ「KINTAI」を題材に開発の基本をやさしく解説するガイドです。

難しい専門用語を丸暗記する必要はありません。「アプリのどこが何を担当しているのか」「AI にどう頼めば壊さずに機能を増やせるのか」という**全体地図**をつかむことを目標にしています。

## このリポジトリにあるドキュメントの使い分け

| ファイル | こんなときに読む |
| --- | --- |
| **`BEGINNER_GUIDE.md`（このファイル）** | アプリの仕組み、ファイルが分かれている理由、AI との進め方を基礎から知りたいとき |
| [`README.md`](README.md) | 自分のパソコンで実際にアプリを起動して動かしたいとき |
| [`SPEC.md`](SPEC.md) | 画面の項目・DB の列・API の仕様など、正確な設計内容を確認したいとき |
| [`TEST_GUIDE.md`](TEST_GUIDE.md) | 「壊れていないこと」を自動でチェックするテストの仕組みを知りたいとき |

---

## 1. このアプリは何でできているの？（3階建てのイメージ）

Web アプリは、大きく分けて **3つの役割** が連携して動いています。レストランに例えるとイメージしやすくなります。

| 層（役割） | レストランに例えると | このアプリで使っている技術 | フォルダ |
| --- | --- | --- | --- |
| **フロントエンド** | お客さまが見る**ホール・メニュー表** | Vue 3 + TypeScript + Vite | `frontend/` |
| **バックエンド** | 注文を受けて調理・確認する**キッチン・ルール係** | Java + Spring Boot + MyBatis | `backend/` |
| **データベース (DB)** | 材料や伝票を大切にしまっておく**冷蔵庫・台帳** | PostgreSQL | `backend/src/main/resources/schema.sql` |

### なぜブラウザの中だけに保存しないの？

JavaScript だけでもブラウザ内（`localStorage` など）に一時保存することはできますが、会社の勤怠システムのような実務アプリでは次の理由から**必ずバックエンドとデータベース**を用意します。

1. **データが消えないようにする**: ブラウザの履歴削除やパソコンの故障・買い替えで勤怠データが消えると業務に支障が出ます。
2. **他人のデータを見せない・書き換えさせない**: ブラウザ側の画面は利用者から書き換えられてしまうため、「ログインしている本人か」「管理者か」のチェックは必ずサーバー側（バックエンド）で行います。
3. **別のパソコンからも同じデータを見られる**: 社員がどの端末からログインしても、同じデータベース上の最新の勤務表を確認できます。

### データベースに入っている 3つの表（テーブル）

データベースの中では、情報が Excel のシートのような「テーブル」に分かれて整理されています（定義は [`schema.sql`](backend/src/main/resources/schema.sql) にあります）。

- **`role_groups`（権限グループ）**: 「管理者（全員の勤怠を見られる）」と「一般（自分の勤怠だけ見られる）」などの役割を管理します。
- **`users`（社員マスター）**: 社員のログイン ID、パスワードのハッシュ値、所属する権限グループなどを保存します。氏名やふりがなは暗号化して保存されます。
- **`attendance_records`（勤怠実績）**: 「どの社員が（`user_id`）」「いつの（`work_date`）」「何時から何時まで働いたか」「休憩・勤怠区分・在宅区分・備考」を 1日 1件ずつ記録します。

---

## 2. 「保存ボタン」を押してから画面に反映されるまでの旅

たとえば、勤務表画面で出勤・退勤時刻を入力して「保存」ボタンを押したとき、裏側では次のようなリレーが起きています。

```text
[1. 画面 (Vue)]
   AttendanceView.vue で入力内容を受け取る
       │
       ▼
[2. 通信係 (TypeScript)]
   attendanceApi.ts が /api/attendances へ送信
   （開発時は vite.config.ts が :5173 → :8080 へ中継）
       │
       ▼
[3. 門番 (Java)]
   AuthInterceptor が「ログイン済みか」を確認
       │
       ▼
[4. 受付窓口 (Java)]
   AttendanceController が注文を受け取り、
   AuthService で「本人または管理者のデータか」を確認
       │
       ▼
[5. ルール係 (Java)]
   AttendanceSaveService が入力チェック・時刻チェック・
   同時更新チェック（楽観的排他制御）を実行
       │
       ▼
[6. DB係 (MyBatis / SQL)]
   AttendanceMapper.xml が PostgreSQL の
   attendance_records テーブルへ保存
       │
       ▼
[7. 返却]
   保存後の最新データを画面に返し、一覧表示を更新する
```

### それぞれのステップで起きていること

1. **画面（[`AttendanceView.vue`](frontend/src/views/attendance/AttendanceView.vue)）**: 画面上の入力フォーム（[`AttendanceForm.vue`](frontend/src/views/attendance/AttendanceForm.vue)）から「日付」「開始時刻」「終了時刻」「休憩時間」などをまとめます。
2. **通信係（[`attendanceApi.ts`](frontend/src/api/attendanceApi.ts)）**: バックエンドの窓口 `/api/attendances` へデータを送ります。開発中は [`vite.config.ts`](frontend/vite.config.ts) の設定により、フロントエンド（`http://localhost:5173`）からバックエンド（`http://localhost:8080`）へ自動で中継されます。
3. **門番（[`AuthInterceptor.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/security/AuthInterceptor.java)）**: コントローラに届く前に「そもそもログインしているか？」を必ずチェックします。ログイン画面など一部の公開 API を除き、未ログインのまま呼ぶと弾かれます。
4. **受付窓口（[`AttendanceController.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/controller/AttendanceController.java)）**: どの URL の注文が来たかを受け取り、[`AuthService.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/service/AuthService.java) を使って「操作しようとしている社員データが本人のものか（または管理者か）」を確認します。
5. **ルール係（[`AttendanceSaveService.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/service/AttendanceSaveService.java)）**: 休憩時間がマイナスになっていないか、終了時刻が開始時刻より前になっていないか、といった業務ルールをチェックします。また、別タブなどで誰かが先に更新していないか（`updated_at` が一致するか）も確認します。
6. **DB係（[`AttendanceMapper.xml`](backend/src/main/resources/mapper/AttendanceMapper.xml)）**: チェックを通ったデータだけを SQL というデータベース用の命令文で PostgreSQL に書き込みます。
7. **返却**: 保存が終わると最新の月次勤怠リストをフロントエンドに返し、画面の表が最新状態に書き換わります。

> **なぜ開発時は Vite（`:5173 → :8080`）で中継しているの？**  
> 開発中は画面（`:5173`）とサーバー（`:8080`）が別ポートで動いているため、そのまま通信するとブラウザのセキュリティ制限（CORS）に引っかかったり、本番公開時に URL を書き換える手間が発生したりします。開発時は Vite のプロキシで中継し、本番では CloudFront 等で同じドメイン配下にまとめることで、コードを書き換えずに安全な「同一オリジン通信」を維持できます。

### よく見かける数字（HTTP ステータスコード）の意味

バックエンドからの返事には、結果を表す 3桁の数字がつきます。意味を知っておくと、エラーの原因を一瞬で切り分けられます。

| 数字 | 意味 | このアプリで起きる例 |
| --- | --- | --- |
| **200** | 成功 | データの取得・保存・削除が正常に終わった |
| **400** | 入力ミス | 必須項目が未入力、終了時刻が開始時刻より前、許可されていない区分名など |
| **401** | 未ログイン | ログインしていない、または一定時間操作せずセッションが切れた |
| **403** | 権限不足 | 一般社員アカウントで管理者専用画面・他人のデータへアクセスしようとした |
| **409** | データの衝突 | 同じ日付の二重登録や、別タブで先に更新・削除されたデータを保存しようとした |

---

## 3. なぜわざわざファイルを分けているの？（迷子にならないための地図）

AI に「勤怠アプリを作って」と丸投げすると、1つのファイルに画面も計算もデータベース処理もすべて詰め込んだコードが出てくることがあります。最初は動いても、あとから次のような困りごとが起きます。

- ボタンの色を少し変えたいだけなのに、保存処理まで壊してしまう
- エラーが出たとき、画面が悪いのかサーバーが悪いのか分からない
- ファイルが長くなりすぎて、AI 自身も全体を読み切れずミスが増える

KINTAI では「見た目」「通信」「業務ルール」「DB保存」をフォルダごとに分けているため、**直したい場所だけをピンポイントで触れる**ようになっています。

### 「〇〇を変えたいときはどこを見る？」早見表

| 変えたいこと・見たいこと | 見るべき場所 | 代表的なファイル例 |
| --- | --- | --- |
| 画面の見た目・ボタン・入力欄 | `frontend/src/views/` | [`views/attendance/`](frontend/src/views/attendance/AttendanceView.vue)（勤務表本体＋専用部品）、[`LoginView.vue`](frontend/src/views/LoginView.vue)、[`UserListView.vue`](frontend/src/views/UserListView.vue) |
| 画面に表示するエラー文言 | `frontend/src/constants/` | [`errorMessages.ts`](frontend/src/constants/errorMessages.ts) |
| サーバーへの通信処理 | `frontend/src/api/` | [`attendanceApi.ts`](frontend/src/api/attendanceApi.ts) |
| フロントとバックの「項目の約束事」 | `api/` | [`openapi.yaml`](api/openapi.yaml) |
| 権限・入力チェック・業務ルール | `backend/src/main/java/.../service/` | [`AttendanceSaveService.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/service/AttendanceSaveService.java)、[`AuthService.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/service/AuthService.java) |
| データベースの表定義・SQL | `backend/src/main/resources/` | [`schema.sql`](backend/src/main/resources/schema.sql)、[`AttendanceMapper.xml`](backend/src/main/resources/mapper/AttendanceMapper.xml) |

> **なぜ `views/attendance/` の中に勤務表本体と子部品をまとめているの？（分割の目安：約500行）**  
> 画面本体（`AttendanceView.vue`）と、その画面専用の部品（`AttendanceKpiCards.vue`・`AttendanceTable.vue`・`AttendanceForm.vue`）を同じフォルダに隣り合わせで配置することで、「どの画面の部品なのか」がフォルダを開いた瞬間に直感的にわかるようにしています（コロケーション構成）。  
> なお、すべての画面を機械的に分割するのではなく、**1ファイルあたり概ね 500 行前後を目安（閾値）**として、大きくなりすぎた画面（例: `AttendanceView.vue`）は子コンポーネントへ切り出し、250 行前後の短い画面（`LoginView.vue` 等）は無理に分けず 1 ファイルで見渡せる状態を維持しています。将来、複数画面で使い回す共通部品が増えた場合のみ `src/components/` に切り出す方針です。

### フロントとバックをつなぐ「契約書」：[`api/openapi.yaml`](api/openapi.yaml)

画面（TypeScript）とサーバー（Java）は違うプログラミング言語で書かれているため、「`workDate` なのか `work_date` なのか」といった名前のズレが起きやすいです。

このアプリでは [`api/openapi.yaml`](api/openapi.yaml) を **共通の契約書** として用意し、ビルド時に次のコードを自動生成しています。

- **バックエンド**: Gradle の `openApiGenerate` が Java のインターフェースとデータ型を生成
- **フロントエンド**: `npm run generate:api` が TypeScript の型定義（`src/types/generated-api.ts`）を生成

これにより、項目名や型の食い違いがあると**アプリを動かす前にプログラムのチェック段階で気づける**仕組みになっています。

> **※ ビルドやエディタで「不使用 import」の警告が出た場合**:  
> バックエンドの自動生成コード（`backend/build/generated/openapi/`）には、OpenAPI Generator のテンプレート仕様上、使われていない `import` 文が含まれることがあります。ビルドや動作には影響がなく、手動で削除しても再生成時に上書きされるため、そのまま無視して問題ありません。

> **※ なぜバックエンドの生成コードは Git 管理外で、フロントの `generated-api.ts` は Git に残しているの？**  
> バックエンド（Java）は `entity/` や `DtoMapper.java` などに具体的な型定義が書かれているため、自動生成コード（`backend/build/generated/openapi/`）が GitHub 上になくてもデータ構造を把握できます。  
> 一方、フロントエンド（TypeScript）は `src/types/attendance.ts` が `generated-api.ts` の型を直接参照しているため、あえて Git 管理に残すことで、**クローンやビルドをしなくても GitHub ブラウザ上だけで API の型定義（項目名・構造）をそのまま読める**ようにしています（`api/openapi.yaml` を更新した際は、`npm run generate:api` で再生成した差分もあわせてコミットする運用です）。

### AI に丸投げすると抜けがちな「実務の工夫」

「ただ動くアプリ」ではなく「仕事で使える品質」にするため、このアプリには次の工夫が入っています。これらも AI に開発を頼むときの大事なチェックポイントです。

- **認可チェックの二重防御**: ログイン確認（`AuthInterceptor`）だけでなく、「自分のデータか管理者か」を各処理で確認しています。
- **個人情報の保護**: パスワードは復元できないハッシュ値（BCrypt）、氏名やふりがなは暗号化してデータベースに保存しています。
- **上書き事故の防止（楽観的排他制御）**: 2つの画面で同じ日の勤怠を同時に開いて片方を更新したあと、古い画面のまま保存しようとすると `updated_at` の不一致を検知して上書きを防ぎます。
- **自動テスト**: 手動確認だけでなく、バックエンド（JUnit）とフロントエンド（Vitest）の自動テストで基本動作を守っています。

### なぜ `@Valid`（Bean Validation）を使わず [`ErrorMessages.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/constant/ErrorMessages.java) に 1ファイルでまとめているの？

実は Spring Boot には `@Valid`（Bean Validation）という自動入力チェック機能があるのですが、これを使うとエラー文言が `ValidationMessages.properties` や各クラスへ分散しやすく、独自の統一レスポンス（`{"message": "..."}`）へ整形するのも一苦労です。

そして開発現場ではよく、定義が分散することを極端に嫌うあまり「エラーメッセージは 1ファイルにまとめろ！」という強いお達しが降ってきます。そこで「Spring の標準仕様で分かれているんです」「YAML で管理しませんか？」と提案しても、「そんなのいいから 1つに統一しろ」「YAML ってなにそれ」と一蹴されてしまう……という、エンジニアなら一度は味わう切ないあるあるが存在します。

このアプリでは、そうした現場のしがらみも最初から回避できるよう、あえて `@Valid` を使わずに [`ErrorMessages.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/constant/ErrorMessages.java) 1ファイルへすべてのメッセージをまとめ、Service 層と [`GlobalExceptionHandler.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/exception/GlobalExceptionHandler.java) で素直に返す設計を選んでいます。

### なぜ Java の Mapper から SQL（XML）へコードジャンプできないの？（MyBatis の仕組み）

コードを読んでいて、Service から [`AttendanceMapper.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/mapper/AttendanceMapper.java) のメソッドをコードジャンプ（`Ctrl + クリック` や、VS Code の `F12`・`Ctrl + F12`、Eclipse の `F3` など）で辿ろうとすると、「実装クラスが見つからない」「インターフェースの定義までしか飛べない」と迷子になることがあります。

通常の Java ではインターフェースの実装クラス（`...Impl.java`）を書くことが多いのですが、**MyBatis では実装クラスを人間が書きません**。アプリ起動時に MyBatis が裏側で自動的に代理クラス（プロキシ）を生成し、Java のインターフェースと XML ファイルの SQL を次の 3つの目印で結びつけています。

1. **XML ファイルの場所**: [`application.yml.example`](backend/src/main/resources/application.yml.example)（ローカルでは `application.yml`）の `mybatis.mapper-locations`（`classpath:mapper/*.xml`）で、読み込む XML ファイルを指定しています。
2. **`namespace` の一致**: XML 側（例：[`AttendanceMapper.xml`](backend/src/main/resources/mapper/AttendanceMapper.xml)）の `<mapper namespace="...AttendanceMapper">` に、対応する Java インターフェースの完全なクラス名を書きます。
3. **`id` とメソッド名の一致**: XML 内の `<select id="findByDateRange">` の `id` と、Java インターフェースのメソッド名（`findByDateRange`）を一致させます。

つまり、**「Java 側で呼ばれているメソッドの SQL 本体を見たいときは、`backend/src/main/resources/mapper/` にある同名の `.xml` ファイルを開いて同じメソッド名の `id` を探す」**と覚えておけば、迷わず処理を追えるようになります。

また、DB のカラム名（例：`work_date` のようなスネークケース）と Java のフィールド名（例：[`AttendanceRecord.java`](backend/src/main/java/com/webDevelopmentLearning/kintai/entity/AttendanceRecord.java) の `workDate` のようなキャメルケース）は表記が異なりますが、[`application.yml.example`](backend/src/main/resources/application.yml.example) で `mybatis.configuration.map-underscore-to-camel-case: true` を設定しているため、XML に変換用の `<resultMap>` を長々と書かなくても自動で値が詰め替えられます。

> **参考**: MyBatis の `<if>` を使った条件分岐（動的 SQL）や XML の書き方を詳しく知りたい場合は、[MyBatis 公式ドキュメント（日本語：動的 SQL）](https://mybatis.org/mybatis-3/ja/dynamic-sql.html) が具体例つきで非常に読みやすくまとまっているのでおすすめです（※ 外部サイトのため、将来リンク切れになっていたらごめんなさい）。

---

## 4. AI にお願いするときのコツ（このアプリを壊さず育てる進め方）

> **前提：AI は人間の頭の中（暗黙の前提）を理解できず、入力する人間の基準を映す鏡です**  
> AI はあなたの脳内にある「ここは外部公開する前提」「セキュリティは気をつけてほしい」といった暗黙の前提を読み取れません。危険な設定や抜け漏れがあっても、AI 側は「別の層や運用で対処するのだろう」と判断して、**「ここは危ないですよ」と警告すら出さずにそのまま実装してしまう**ことがあります。  
> また、AI は指示を出す人間の前提や基準をそのまま映す鏡でもあります（曖昧な指示や「動けばよい」という丸投げからは、設計意図のないコードしか返ってきません）。そのため、「何を守りたいか」「どんな制約・対策が必要か」は、必ず人間の言葉で明示的に AI へ伝える必要があります。

AI コーディングで一番多い失敗は、**「〇〇機能を追加して」と大きなお願いを一度に出して、あちこちが同時に壊れること**です。このアプリを題材に練習するときは、次の 4ステップで進めるのがおすすめです。

### うまくいく 4ステップ

1. **まず設計を相談する（コードを書く前に話す）**
   いきなりコードを書かせず、[`SPEC.md`](SPEC.md) や [`api/openapi.yaml`](api/openapi.yaml) を読ませたうえで「どこをどう変えるべきか」を先に提案させます。
2. **作業を小さく分ける**
   たとえば新しい入力項目を足すなら、次のように順番に進めます。
   - ステップA：仕様書（[`SPEC.md`](SPEC.md)・[`api/openapi.yaml`](api/openapi.yaml)）と DB（[`schema.sql`](backend/src/main/resources/schema.sql)）を決める
   - ステップB：バックエンド（保存・チェック処理とテスト）を直す
   - ステップC：フロントエンド（画面表示と入力フォーム）を直す
3. **毎回テストとビルドで壊れていないか確認する**
   AI が「直しました」と言っても、必ず手元でテスト・ビルドを動かして確認します（手順は [`README.md`](README.md) も参照してください）。
   - バックエンド（`backend/` フォルダで実行）: `.\gradlew.bat test`
   - フロントエンド（`frontend/` フォルダで実行）: `npm run test` と `npm run build`
4. **分からないことは AI に「解説だけ」頼む**
   コードを変えさせる前に「このファイルは何をしているの？」と質問すると、仕組みの理解と AI への指示出しの両方が上達します。

### そのまま使えるプロンプト例

#### 例1：コードの仕組みを教えてもらう（読み解き練習）

```text
初心者にわかるように、コードは変更せずに解説だけしてください。
`AttendanceView.vue` で「保存」ボタンを押してから、バックエンドの
`AttendanceSaveService.java` に届くまでの流れを、使われているファイル名と
関数名を挙げながら順番に説明してください。
```

#### 例2：機能追加を安全に相談する（設計ファースト）

```text
このアプリに「〇〇」の機能を追加したいです。
まだコードは書かずに、まず `SPEC.md` と `api/openapi.yaml` を確認したうえで、
1. 変更が必要になるファイル一覧
2. データベースやAPIで気をつけるべき点
3. 作業を小さく分けたステップ案
を提案してください。
```

#### 例3：直したあとにテスト確認まで頼む

```text
ステップB（バックエンドの修正）を実装してください。
対応する単体テストも追加し、最後に `.\gradlew.bat test` を実行して
テストが通ることを確認してください。
```

---

## 5. よくあるエラーと「AI への聞き方」

開発中にエラーが出ても焦る必要はありません。まずはメッセージをよく読み、どこで止まっているかを切り分けましょう。

### よくあるつまずき一覧

| 画面・ターミナルに出る症状 | よくある原因 | まず確認すること |
| --- | --- | --- |
| **「バックエンドサーバーに接続できません。Spring Boot が起動しているか確認してください。」** | フロントエンドだけ起動していて、バックエンド（Java）が起動していない | バックエンド用のターミナルで `.\gradlew.bat bootRun` が動いているか確認する（ポート `8080`） |
| **バックエンド起動時に DB 接続エラーが出て止まる** | PostgreSQL が起動していない、`kintai` DB が未作成、またはパスワード不一致 | PostgreSQL のサービス起動、`CREATE DATABASE kintai;` の実行、[`application.yml.example`](backend/src/main/resources/application.yml.example) から作成した `application.yml` の `password` を確認する |
| **画面が真っ白・ボタンを押しても無反応** | 画面側の JavaScript/Vue でエラーが起きている | ブラウザで `F12` キーを押し、「Console」タブの赤いエラーや「Network」タブの赤い通信を確認する |
| **「他の操作によりデータが更新または削除されています。」** | 複数タブで同じ勤怠を開いて更新した等による、上書き防止の正常な動作 | 画面が最新の状態に再読み込みされるため、最新の内容を確認してからもう一度操作する |
| **ビルドやエディタで `build/generated/openapi/` 配下に「不使用 import（未使用インポート）」の警告が出る** | OpenAPI Generator がテンプレートに沿って必要な型を一律で `import` 出力する仕様によるもの | 自動生成コード側の仕様であり、ビルド・動作には影響しないためそのまま無視して問題ない（手動で消しても再生成時に上書きされる） |

### AI にエラーを聞くときの「4点セット」

「エラーが出ました。直してください」だけだと AI も原因を当てずっぽうで直そうとしてしまいます。次の **4点セット** をそのまま渡すと、一発で正確な原因にたどり着きやすくなります。

1. **何をしたかったか**（例：勤務表で 12/3 の出勤を保存しようとした）
2. **出たエラーメッセージの全文**（画面の文字や赤い警告をそのままコピー）
3. **ターミナルやブラウザ（F12）のログ**（バックエンドのエラー行や Network のステータス番号）
4. **直前に変更したこと**（例：DB の列を増やした、まだ何も触っていない、など）

#### AI へエラー調査を頼むときのテンプレート

```text
以下のエラーが出て進めなくなりました。原因候補と確認・修正方法を教えてください。

1. やろうとした操作：
（例：ローカルでバックエンドを起動しようとした）

2. 画面やターミナルに出たメッセージ：
（ここにエラー全文を貼り付け）

3. ブラウザの F12（Console / Network）やターミナルの追加ログ：
（あればここに貼り付け）

4. 直前に行った変更：
（例：application.yml を作成した直後）
```

---

## 次に読むドキュメント

このガイドで全体像がつかめたら、次は [`README.md`](README.md) の手順に沿って実際に自分のパソコンで動かしてみましょう。画面を触りながら [`SPEC.md`](SPEC.md) や [`TEST_GUIDE.md`](TEST_GUIDE.md) を少しずつ眺めると、Web 開発と AI 開発のつながりがさらにクリアになります。
