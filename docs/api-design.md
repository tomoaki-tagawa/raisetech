# API設計

> 要件定義書の一部。全体像は [requirements.md](requirements.md) を参照。テーブルの詳細は [db-design.md](db-design.md) を参照。

## 1. API 一覧

画面とサーバーのやり取りは、JSON を使った REST API で行う。

| No. | メソッドと URL | 内容 | 対応する機能 |
|---|---|---|---|
| A1 | `GET /api/cards` | 全カードを取得する（画面の起動時に呼ぶ） | F6 |
| A2 | `POST /api/cards` | カードを1枚追加する。指定した列の末尾に入る | F1 |
| A3 | `DELETE /api/cards/:id` | カードを1枚削除する。残ったカードの順番は詰める | F2 |
| A4 | `PATCH /api/cards/:id/move` | カードを、指定した列の指定した位置へ移動する。同じ列内の移動も同じ API を使う | F3, F4 |
| A5 | `POST /api/columns/:status/sort` | 指定した列のカードを、指定した基準で並べ替えて保存する | F5 |
| A6 | `PUT /api/cards/:id` | カードのタイトル・説明・優先度・期限を直す。列と位置は変えない | F7 |

- A4 は、移動元と移動先の列の `position` をまとめて書き換える。途中で失敗したときに中途半端にならないよう、サーバーの処理（Service）に `@Transactional` を付けて、1つのトランザクションで行う。A5 も同じ。
- A5 の基準は `priority`（優先度順）/ `dueDate`（期限順）/ `title`（タイトル順）/ `createdAt`（追加順）。
- 失敗したときは、**どのエラーも同じ形の JSON** で返す（`{ "message": "…", "errors": [ { "field": "…", "message": "…" } ] }`。項目ごとの違反がないときは `errors` は空）。画面はそれを見て、分かりやすいメッセージを出す。Spring Boot 標準の形（`timestamp` / `status` / `path` など）は返さない。
  - コントローラーまで届いた例外は `ApiExceptionHandler`、コントローラーの外のエラー（`/error`）は `web/ApiErrorController` が、同じ形に整える。

  | 状況 | ステータス | message |
  |---|---|---|
  | 入力のルール違反 | 400 | 入力内容を確認してください（`errors` に項目ごと） |
  | JSON が壊れている・日付の書式違い | 400 | 送られた内容を読み取れませんでした。… |
  | `id` が数字でない | 400 | id は数字で指定してください |
  | 列の名前が不正 | 400 | 列は todo / doing / done のどれかにしてください |
  | 許可していない Host | 403 | 許可されていない Host です |
  | カードがない | 404 | カードが見つかりません |
  | 存在しない URL・`/error` を直接開いた | 404 | URL が見つかりません |
  | その URL で使えないメソッド | 405 | この URL では、そのメソッドは使えません |
  | 受け取れない形式（Accept） | 406 | 返せる形式（JSON）で受け取ってください |
  | 本文が大きすぎる | 413 | 送られた内容が大きすぎます |
  | Content-Type が JSON でない | 415 | 送る形式が違います（application/json で送ってください） |
  | 想定外の失敗 | 500 | サーバーでエラーが起きました（例外の中身は返さず、ログにだけ残す） |

  - 例外：Tomcat がアプリに渡す前に弾く、解釈できないリクエスト（例：`/api/cards/%`）は、Tomcat 自身の簡素な HTML のエラーが返る（アプリでは制御できない）。
- 受け取る値の必須・文字数・範囲のチェックは、Bean Validation で行う。NUL 文字（PostgreSQL が保存できない）や、極端な日付（DB が受け付けない）は、入口で 400 にする。
- リクエストの **Host ヘッダー**は、`localhost` / `127.0.0.1` / `[::1]`（ポートは問わない）だけを受け付ける。それ以外は **403 Forbidden**（`{ "message": "許可されていない Host です", "errors": [] }`）。ログインがないこのアプリで、悪意あるサイトが自分のドメインを 127.0.0.1 に向けて API を読み書きする攻撃（DNS リバインディング）を防ぐため。許可する名前は `application.yml` の `app.allowed-hosts`。
- リクエストの本文は **16 KB まで**。これより大きいと、本文を読まずに **413 Payload Too Large**（`{ "message": "送られた内容が大きすぎます", "errors": [] }`）を返す。Content-Length のない分割送信は、16 KB を超えた時点で読み込みを打ち切り、400 になる。

画面とやり取りするカードの JSON の例（A1 の結果の一部）:

```json
{
  "cards": [
    {
      "id": 1,
      "title": "英単語を覚える",
      "description": "Unit 3 の20語",
      "priority": "high",
      "dueDate": "2026-12-20",
      "status": "todo",
      "position": 0,
      "createdAt": "2026-12-11T10:00:00+09:00"
    }
  ]
}
```

- API の中の項目名は、JavaScript の慣習に合わせて `dueDate` / `createdAt` とする。DB の `due_date` / `created_at` とは、Spring Boot（JPA）が自動で対応づける。

### A2 カードの登録（`POST /api/cards`）の詳細

リクエスト（JSON）:

```json
{ "title": "牛乳を買う", "description": "低脂肪", "priority": "high", "dueDate": "2026-12-20", "status": "todo" }
```

| 項目 | 必須 | ルール | 省略したとき |
|---|---|---|---|
| title | ○ | 空・空白だけは不可、最大50文字、NUL 文字（U+0000）は不可 | エラー |
| description | | 最大500文字、NUL 文字（U+0000）は不可 | なし（null） |
| priority | | `high` / `medium` / `low` | `medium` |
| dueDate | | `YYYY-MM-DD`（2000-01-01 〜 2100-12-31 の範囲） | なし（null） |
| status | | `todo` / `doing` / `done`（追加先の列） | `todo` |

- 成功したら **201 Created**。作ったカード1枚を、A1 と同じ形で返す。`id`、`position`、`createdAt` はサーバーが決める（送られても無視する）。
- `position` は、指定した列の末尾（その列の最大 + 1。空の列は 0）。
- 失敗したら **400 Bad Request**。次の形の JSON を返す。

```json
{ "message": "入力内容を確認してください", "errors": [ { "field": "title", "message": "タイトルは必須です" } ] }
```

- 入力のルール違反（必須、文字数、決まった値）は `errors` に項目ごとに入る。JSON が壊れている、日付の書式が違うなど、読み取れない場合は `message` のみで `errors` は空。
- チェックは3段階: ① API の入口（Bean Validation。`CreateCardRequest`）、② Service で省略値を補う、③ DB の制約（最後の砦）。エラーの JSON への整形は `ApiExceptionHandler` が行う。

### A3 カードの削除（`DELETE /api/cards/:id`）の詳細

リクエストの本体（body）はない。消したいカードの `id` を URL に入れる。

| 場合 | 返事 |
|---|---|
| 成功 | **204 No Content**（返す中身はなし） |
| その `id` のカードがない | **404 Not Found**（`message` に「カードが見つかりません」、`errors` は空） |
| `id` が数字でない（例：`/api/cards/abc`） | **400 Bad Request**（`message` に「id は数字で指定してください」、`errors` は空） |

- 404・400 の JSON の形は、A2 と同じ（`message` と `errors`）。
- **残ったカードの順番を詰める。** 消したカードと同じ列で、`position` が消したカードより大きいものを、1つずつ前へ（`position - 1`）。例：`[0, 1, 2, 3]` の `1` を消すと、残りは `[0, 1, 2]` になる。
- 「削除」と「順番を詰める」は、1つのトランザクションで行う。途中で失敗したら、全部なかったことになる。
- 画面は、404 を「もう消えている」と受け取り、成功と同じに扱って、画面からカードを外す。

### A4 カードの移動（`PATCH /api/cards/:id/move`）の詳細

```json
{ "status": "doing", "position": 1 }
```

- `status`：移動先の列（`todo` / `doing` / `done`）。必須。
- `position`：移動先の列で、**動かすカードを取り除いたあと**に、何番目に入れるか（0 から数える）。必須で、0 以上。列の枚数より大きければ、末尾に置く。同じ列の中の移動も、同じ意味。

| 場合 | 返事 |
|---|---|
| 成功 | **200 OK** + 動かしたカード1枚（新しい `status` と `position` が入る） |
| `status` が不正・なし、`position` が負・なし、JSON が壊れている | **400 Bad Request**（A2 と同じ形：`message` と `errors`） |
| その `id` のカードがない | **404 Not Found**（「カードが見つかりません」） |
| `id` が数字でない | **400 Bad Request**（「id は数字で指定してください」） |

- **順番の決め方**：① 動かすカードを、元の列から取り除く → ② 移動先の列の `position` 番目に差し込む → ③ 移動先と元の列を、0, 1, 2, … と振り直す（同じ列の移動なら、その1列だけ）。例：`[A, B, C, D]` の `D` を `position: 0` で動かすと `[D, A, B, C]`。
- 「取り除く → 差し込む → 振り直す」は、1つのトランザクションで行う。途中で失敗したら、全部なかったことになる。振り直しは列の全カードを書き直すので、`position` に抜けがあっても、移動のたびに直る。
- 画面は、返事を待たずに先にカードを動かし、失敗したら元に戻す。画面でも同じ手順で順番を作るので、保存後と同じ並びになる。

### A5 列の並び替え（`POST /api/columns/:status/sort`）の詳細

`:status` は `todo` / `doing` / `done`。

```json
{ "by": "priority" }
```

- `by`：並べ替えの基準。必須。`priority`（優先度順）/ `dueDate`（期限順）/ `title`（タイトル順）/ `createdAt`（追加順）。

| 場合 | 返事 |
|---|---|
| 成功 | **200 OK** + `{ "cards": [...] }`（その列のカード全部を、並べ替えたあとの順番で。`position` は 0 からの連番） |
| `by` が不正・なし、JSON が壊れている | **400 Bad Request**（A2 と同じ形：`message` と `errors`） |
| `:status` が `todo` / `doing` / `done` 以外 | **400 Bad Request**（「列は todo / doing / done のどれかにしてください」） |
| カードが 0〜1 枚の列 | **200 OK**（そのまま返す） |

- **並び順**：優先度順＝高 → 中 → 低。期限順＝近い順（期限なしは最後）。タイトル順＝五十音・アルファベット順（Java の `Collator`（日本語）。英字 → ひらがな・カタカナ → 漢字の順になる）。追加順＝作成日時が古い順。
- 同じ値のカードは、**今の並びのまま**（安定ソート）。
- 「並べ替える → 0, 1, 2, … と振り直す」は、1つのトランザクションで行う。他の列は触らない。
- 画面は先回りして動かさず、返ってきた順番を、その列に反映する（並び順の計算を、画面と API の2か所に持たないため）。

### A6 カードの編集（`PUT /api/cards/:id`）の詳細

```json
{ "title": "牛乳を買う", "description": null, "priority": "high", "dueDate": "2026-12-25" }
```

- 直せる4項目を**まとめて送り、まるごと置き換える**（`PUT`）。説明や期限を空にするときは、`null` を送る。
- `title` と `description` は、NUL 文字（U+0000）を含められない。`dueDate` は 2000-01-01 〜 2100-12-31 の範囲（A2 と同じ）。
- `title`：必須（空白だけは不可）、50文字以内。`description`：500文字以内（`null` 可）。`priority`：必須で `high` / `medium` / `low`（登録と違って、省略時の初期値はない）。`dueDate`：`YYYY-MM-DD`（`null` 可）。
- **列（`status`）と位置（`position`）は受け取らない。** 変えるのは、移動（A4）の仕事。編集しても、並びは変わらない。

| 場合 | 返事 |
|---|---|
| 成功 | **200 OK** + 更新後のカード1枚（`status`・`position`・`createdAt` は変わらない） |
| 入力のルール違反、JSON が壊れている | **400 Bad Request**（A2 と同じ形：`message` と `errors`） |
| その `id` のカードがない | **404 Not Found**（「カードが見つかりません」） |
| `id` が数字でない | **400 Bad Request**（「id は数字で指定してください」） |

- 「探す → 4項目を書き換える」は、1つのトランザクションで行う。保存の命令は書かず、変わった値を JPA が自動で UPDATE する。

## 2. 処理の流れの例（カードを別の列へ移動する）

```mermaid
sequenceDiagram
    actor User as 利用者
    participant B as ブラウザ
    participant S as サーバー
    participant D as DB

    User->>B: カードを別の列へドラッグして離す
    B->>S: PATCH /api/cards/3/move（移動先の列と位置）
    S->>D: トランザクション開始
    S->>D: 移動先の列の順番をあける
    S->>D: カードの列と位置を更新する
    S->>D: 移動元の列の順番を詰める
    D-->>S: コミット（確定）
    S-->>B: 更新後のカードを返す
    B-->>User: 画面を更新して表示する
```
