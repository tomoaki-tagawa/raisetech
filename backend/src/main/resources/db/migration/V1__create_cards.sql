-- カード（タスク）のテーブル。設計は docs/db-design.md を参照。
CREATE TABLE cards (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title       VARCHAR(50)  NOT NULL,
    description VARCHAR(500),
    priority    VARCHAR(10)  NOT NULL DEFAULT 'medium',
    due_date    DATE,
    status      VARCHAR(10)  NOT NULL DEFAULT 'todo',
    position    INTEGER      NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_cards_priority CHECK (priority IN ('high', 'medium', 'low')),
    CONSTRAINT ck_cards_status   CHECK (status IN ('todo', 'doing', 'done'))
);

-- 列（status）ごとにカードを順番（position）どおり取り出すため
CREATE INDEX idx_cards_status_position ON cards (status, position);
