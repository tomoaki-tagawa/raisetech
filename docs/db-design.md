# DB設計

> 要件定義書の一部。全体像は [requirements.md](requirements.md) を参照。

## 1. ER図

DB のテーブルは `cards`（カード）の1つだけ。列（状態）と優先度は固定の値なので、別テーブルにはせず、カードの `status` / `priority` の値として持つ（決まった値以外は DB が受け付けない）。図では関係を分かりやすくするために、別のエンティティとして描いている。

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
        int id PK "自動で採番"
        string title "必須・最大50文字"
        string description "任意・最大500文字"
        string priority FK "必須・初期値 medium"
        string due_date "任意・YYYY-MM-DD"
        string status FK "所属する列・初期値 todo"
        int position "列内の表示順（0から）"
        string created_at "作成日時（ISO 8601）"
    }
```

## 2. テーブル定義（cards）

| 項目名 | 型 | 必須 | 内容 |
|---|---|---|---|
| id | INTEGER | ○（主キー） | カードの識別子。追加時に自動で採番する |
| title | TEXT | ○ | タイトル |
| description | TEXT | - | 説明（なければ空） |
| priority | TEXT | ○ | `high` / `medium` / `low` のいずれか（初期値: `medium`） |
| due_date | TEXT | - | 期限（`2026-12-20` の形式。なければ空） |
| status | TEXT | ○ | 所属する列。`todo`（未着手） / `doing`（作業中） / `done`（完了）（初期値: `todo`） |
| position | INTEGER | ○ | 同じ列内での表示順（0, 1, 2…） |
| created_at | TEXT | ○ | 作成日時（`2026-12-11T10:00:00` の形式） |

- `status` と `priority` は、決まった値以外を DB が受け付けないようにする（CHECK 制約）。
- 列ごとのカード取得と並べ替えを速くするため、`status` と `position` の組み合わせにインデックスを付ける。
- 項目名を `column` や `order` にしないのは、SQL の予約語（SQL 自身が使う言葉）と重なるため。
