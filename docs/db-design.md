# DB設計

> 要件定義書の一部。全体像は [requirements.md](requirements.md) を参照。

## 1. ER図

DB は PostgreSQL。テーブルは `cards`（カード）の1つだけ。列（状態）と優先度は固定の値なので、別テーブルにはせず、カードの `status` / `priority` の値として持つ（決まった値以外は DB が受け付けない）。図では関係を分かりやすくするために、別のエンティティとして描いている。

```mermaid
erDiagram
    STATUS ||--o{ CARD : "含む"
    PRIORITY ||--o{ CARD : "設定される"

    STATUS {
        string code PK "todo / doing / done（固定）"
        string name "未着手 / 作業中 / 完了"
    }

    PRIORITY {
        string code PK "high / medium / low（固定）"
        string name "高 / 中 / 低"
    }

    CARD {
        bigint id PK "自動で採番"
        varchar title "必須・最大50文字"
        varchar description "任意・最大500文字"
        varchar priority FK "必須・初期値 medium"
        date due_date "任意"
        varchar status FK "所属する列・初期値 todo"
        int position "列内の表示順（0から）"
        timestamptz created_at "作成日時"
    }
```

## 2. テーブル定義（cards）

| 項目名 | 型 | 必須 | 内容 |
|---|---|---|---|
| id | BIGINT（`GENERATED ALWAYS AS IDENTITY`） | ○（主キー） | カードの識別子。追加時に DB が自動で採番する |
| title | VARCHAR(50) | ○ | タイトル |
| description | VARCHAR(500) | - | 説明（なければ空） |
| priority | VARCHAR(10) | ○ | `high` / `medium` / `low` のいずれか（初期値: `medium`） |
| due_date | DATE | - | 期限（年月日。なければ空） |
| status | VARCHAR(10) | ○ | 所属する列。`todo`（未着手） / `doing`（作業中） / `done`（完了）（初期値: `todo`） |
| position | INTEGER | ○ | 同じ列内での表示順（0, 1, 2…） |
| created_at | TIMESTAMPTZ | ○ | 作成日時（タイムゾーン付き。追加時に現在時刻を入れる） |

- `status` と `priority` は、決まった値以外を DB が受け付けないようにする（CHECK 制約）。
- 列ごとのカード取得と並べ替えを速くするため、`status` と `position` の組み合わせにインデックスを付ける。
- 項目名を `column` や `order` にしないのは、SQL の予約語（SQL 自身が使う言葉）と重なるため。
- テーブルは、Flyway の SQL ファイル（`backend/src/main/resources/db/migration/V1__create_cards.sql`）で作る。テーブルの変更も、新しい SQL ファイルを足して行う。
