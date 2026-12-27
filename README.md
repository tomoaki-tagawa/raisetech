# 🌸 かわいいタスクボード

Trello のような、3列のタスク管理アプリです。
React + Spring Boot + PostgreSQL で、Web アプリを端から端まで作る学習用のプロジェクトです。

![かわいいタスクボードの画面](docs/images/board.png)

## できること

| 機能 | 状態 |
|---|---|
| カードの一覧表示（未着手・作業中・完了） | ✅ できる |
| カードの追加 | ⬜ これから |
| カードの削除 | ⬜ これから |
| ドラッグ&ドロップで移動 | ⬜ これから |
| 列ごとの並べ替え（優先度・期限など） | ⬜ これから |

## 使っている技術

| 領域 | 技術 | バージョン |
|---|---|---|
| 画面 | React / TypeScript / Vite | 19.3.1 / 5.9.3 / 8.4.4 |
| バックエンド | Java / Spring Boot | 21 / 4.2.0 |
| データベース | PostgreSQL（Docker） | 18 |

選んだ理由や、ライブラリの詳しいバージョンは [技術スタック](docs/tech-stack.md) にあります。

## しくみ

```mermaid
flowchart LR
    B["ブラウザ<br/>React"] -->|"localhost:5173"| V["Vite<br/>開発サーバー"]
    V -->|"/api を転送<br/>localhost:8080"| S["Spring Boot<br/>REST API"]
    S -->|"SQL<br/>localhost:5432"| D[("PostgreSQL<br/>Docker")]
```

## 動かし方

Windows（PowerShell）の手順です。

### 必要なもの

- JDK 21
- Node.js 24
- Docker Desktop

### 初回だけ

```powershell
git clone https://github.com/tomoaki-tagawa/raisetech.git
cd raisetech
copy .env.example .env     # .env を開いて、POSTGRES_PASSWORD を自分の値に変える
cd frontend
npm install
cd ..
```

### 起動

Docker Desktop を起動してから、ターミナルを2つ使います。

**ターミナル1：DB とバックエンド**

```powershell
docker compose up -d
cd backend
.\mvnw.cmd spring-boot:run
```

**ターミナル2：画面**（`Started TaskboardApplication` と出てから）

```powershell
cd frontend
npm run dev
```

ブラウザで http://localhost:5173 を開きます。

> `npm` が「スクリプトの実行が無効」と言われる場合は、`npm.cmd install`、`npm.cmd run dev` のように `.cmd` を付けてください。

### コードのチェック（画面）

```powershell
cd frontend
npm run lint    # ESLint（Hook の使い方・アクセシビリティなど）。エラーが 0 件ならOK
```

### テスト（バックエンド）

```powershell
cd backend
.\mvnw.cmd test      # 速いテストだけ（Docker 不要・数秒）
.\mvnw.cmd verify    # DB を使うテストも含めた全部（Docker Desktop の起動が必要）
```

`verify` は、テスト専用の使い捨て PostgreSQL を自動で立てて終わると消します。あなたの DB（5432）には触りません。

### 終了

1. 両方のターミナルで `Ctrl + C`
2. プロジェクトのルートで `docker compose stop`

DB のデータは残ります。`docker compose down -v` はデータが消えるので使いません。

## 動作確認用の URL

| URL | 内容 |
|---|---|
| http://localhost:5173 | 画面 |
| http://localhost:8080/api/cards | カードの一覧（JSON） |
| http://localhost:8080/actuator/health | ヘルスチェック（`db` が `UP` なら DB につながっている） |

## フォルダー構成

```
raisetech/
├── frontend/           画面（React + TypeScript + Vite）
├── backend/            REST API（Java + Spring Boot）
│   └── src/main/resources/db/migration/   テーブル定義（Flyway の SQL）
├── docs/               設計書
├── docker-compose.yml  PostgreSQL
├── .env.example        DB の接続情報の見本
└── CLAUDE.md           Claude Code 向けの開発ルール
```

## 設計書

- [要件定義書](docs/requirements.md)
- [機能一覧](docs/features.md)
- [画面設計](docs/screen-design.md)
- [DB 設計](docs/db-design.md)
- [API 設計](docs/api-design.md)
- [技術スタック](docs/tech-stack.md)

## 開発の進め方

`main` は保護されています。変更は Issue → ブランチ → プルリクエスト → マージ の流れで入れます。詳しくは [CLAUDE.md](CLAUDE.md) を参照してください。
