# 技術スタック

> 要件定義書の一部。全体像は [requirements.md](requirements.md) を参照。

## バージョン

2026-12-17 時点で、実際に使っているバージョン。上げたときは、この表も直す。

| 領域 | 技術 | バージョン | 決めている場所 |
|---|---|---|---|
| バックエンド | Java（Eclipse Temurin） | 21（21.0.13） | `backend/pom.xml` の `java.version` |
| | Spring Boot | 4.2.0 | `backend/pom.xml` の `parent` |
| | Maven | 3.10.2 | `backend/.mvn/wrapper/maven-wrapper.properties` |
| | Tomcat（組み込み） | 11.0.27 | Spring Boot が決める |
| | Hibernate（JPA） | 7.4.15 | Spring Boot が決める |
| | Flyway | 12.11.0 | Spring Boot が決める |
| | PostgreSQL JDBC ドライバ | 42.7.14 | Spring Boot が決める |
| 画面 | React / React DOM | 19.3.1 | `frontend/package-lock.json` |
| | TypeScript | 5.9.3 | `frontend/package-lock.json` |
| | Vite | 8.4.4 | `frontend/package-lock.json` |
| | @vitejs/plugin-react | 6.3.1 | `frontend/package-lock.json` |
| | Node.js / npm | 24.19.0 / 11.17.0 | 各 PC にインストールした版 |
| データベース | PostgreSQL | 18（18.7） | `docker-compose.yml` の `image: postgres:18`。18 系の中の版は、イメージを取得した時点で決まる |

## 1. 技術選定

バックエンドは Java + Spring Boot、画面は React（Next.js は使わない）、DB は PostgreSQL を使う。その他のツールは、この3つに合わせて選んでいる。

### 1.1 バックエンド

| 領域 | 採用 | 選定理由 |
|---|---|---|
| 言語 | Java 21（長期サポート版。Eclipse Temurin） | 長期サポート版で、Spring Boot の最新版が対応している |
| フレームワーク | Spring Boot 4 + Spring Web | REST API を作る、Java の標準的な選択 |
| ビルドツール | Maven（`mvnw` ラッパーを使う） | 設定の書き方が決まっていて迷いにくい。ラッパーを使うので、Maven 自体のインストールは不要 |
| DB アクセス | Spring Data JPA（Hibernate）+ PostgreSQL JDBC ドライバ | Spring Boot の定番。Java の項目名（`dueDate`）と DB の項目名（`due_date`）を自動で対応づけてくれる |
| DB 構造の管理 | Flyway（SQL ファイルでテーブルを作る） | テーブル作成を SQL で書くので SQL の学習になり、変更の履歴も残る |
| 入力チェック | Bean Validation（Spring Boot 標準） | 受け取る値の必須・文字数を、宣言で書ける |
| テスト（バックエンド） | JUnit 5 + Mockito + Spring Boot Test（`@WebMvcTest`、`@DataJpaTest`）+ Testcontainers | 計算・API の入口は速いテスト（`*Test`、Docker 不要）、DB を使うものは本物の PostgreSQL（Docker）を自動起動して確かめる（`*IT`）。画面のテスト（Vitest）は予定 |

### 1.2 画面（フロントエンド）

| 領域 | 採用 | 選定理由 |
|---|---|---|
| UI ライブラリ | React + TypeScript | 画面を部品（コンポーネント）に分けて作れる。TypeScript で、API とやり取りする値の型の間違いを早く見つけられる |
| 開発・ビルド | Vite | React の開発サーバーとビルドを、少ない設定で使える（Node.js 上で動く） |
| 画面の形 | 1画面のみの SPA。Next.js は使わない | 画面は1つで、サーバー側での描画やページ遷移が要らないため |
| サーバーとの通信 | fetch（ブラウザ標準）で REST API を呼ぶ（データは JSON）。開発中は Vite のプロキシで `/api` を Spring Boot へ中継する | 追加の道具が要らない。プロキシを使うので、開発中の CORS 設定を省ける |
| ドラッグ&ドロップ | ブラウザ標準の Drag and Drop API を React から使う（ライブラリなし） | 仕組みを自分で実装して学ぶため。`mock/` のコードの考え方を流用できる |
| 見た目 | 素の CSS（フレームワークなし）。`mock/style.css` を流用 | かわいいデザインを自由に作り込める。モックのデザインをそのまま使える |
| フォント | OS 標準フォント（外部からは読み込まない） | 外部通信をなくし、どの環境でも見た目が変わらないようにするため。丸ゴシック系（例: Hiragino Maru Gothic ProN）を優先指定し、なければ OS 標準のゴシック体で表示する |
| コードのチェック | ESLint 10（typescript-eslint・react-hooks・jsx-a11y）。`npm run lint` | 型（`tsc`）では見つからない、Hook の使い方の落とし穴やアクセシビリティの問題を、書いた時点で指摘してくれる。`eslint-plugin-jsx-a11y` は ESLint 10 への正式対応前のため、`package.json` の `overrides` で依存の表示だけ許可している（検査は動作確認済み） |
| テスト（任意） | Vitest + React Testing Library（予定。まだ導入していない） | Vite と相性が良い |

### 1.3 データベースと開発環境

| 領域 | 採用 | 選定理由 |
|---|---|---|
| データベース | PostgreSQL 18（公式 Docker イメージ） | 実務で広く使われている。SQL・テーブル設計・トランザクションなど、DB の基本を一通り学べる |
| DB の起動 | Docker Desktop + Docker Compose（`docker-compose.yml`） | コマンド1つで起動・削除でき、PC に PostgreSQL を直接入れずに済む。他の PC でも同じ環境を作れる |
| エディター | VS Code（Extension Pack for Java、ESLint など） | 現在使っているエディターのまま、Java も React も扱える |
| バージョン管理 | Git / GitHub | バージョン管理も学習範囲に含める |

### 1.4 採用しなかったもの

| 候補 | 見送った理由 |
|---|---|
| Next.js | 利用者が指定した対象外の選択。1画面のアプリで、サーバー側での描画やページ遷移も要らないため |
| Node.js + Express（バックエンド） | バックエンドは Java + Spring Boot で学ぶことにしたため |
| SQLite | 実務でよく使われる PostgreSQL を学ぶことにしたため |
| localStorage（ブラウザ内の保存領域） | 当初の案。サーバーと DB を学ぶという目的に合わないため |
| MyBatis / JdbcTemplate | Spring Boot では JPA が標準で、解説も多いため。SQL は Flyway のテーブル作成で書いて学ぶ |
| Gradle | Maven のほうが設定の書き方が決まっていて、迷いにくいため（Gradle でも作れる） |
| Redux などの状態管理ライブラリ | 画面は1つで、状態も少ないため。React 標準の機能で足りる |
| UI ライブラリ（MUI など） | 独自のかわいいデザインを作るため |
| ドラッグ&ドロップ用ライブラリ（dnd-kit など） | 実装の仕組みを学ぶことが目的のため |

## 2. システム構成

自分の PC の中で、ブラウザ・Spring Boot・PostgreSQL（Docker コンテナ）の3つが動く。ブラウザは Spring Boot に依頼（API）を送り、Spring Boot だけが DB を読み書きする。ブラウザは DB に直接触れない。

```mermaid
flowchart LR
    subgraph PC["自分の PC"]
        Browser["ブラウザ<br/>React + TypeScript<br/>（画面の表示と操作）"]
        Vite["Vite 開発サーバー<br/>（画面ファイルの配信<br/>/api を Spring Boot へ中継）"]
        Server["Spring Boot<br/>Java 21<br/>（REST API）"]
        subgraph Docker["Docker"]
            DB[("PostgreSQL")]
        end
    end

    Browser -- "画面を開く（localhost:5173）" --> Vite
    Browser -- "API を呼ぶ（fetch / JSON）" --> Vite
    Vite -- "/api を中継（localhost:8080）" --> Server
    Server -- "SQL で読み書き（JPA）" --> DB
```

## 3. 開発環境の準備

このPCには、Node.js（v24）・npm・Git・VS Code が入っている。次の2つを追加で入れる。

| 道具 | インストール（PowerShell） | 確認 |
|---|---|---|
| JDK 21 | `winget install EclipseAdoptium.Temurin.21.JDK` | `java -version` |
| Docker Desktop | `winget install Docker.DockerDesktop` | `docker --version` |

- Maven は、プロジェクトに入る `mvnw`（ラッパー）を使うので、別にインストールしない。
- Docker Desktop を Windows で使うには WSL2 が必要。インストール時に案内が出る。再起動が必要になることがある。
- Docker Desktop は、個人の学習目的なら無料で使える。会社などの組織で使う場合は、ライセンスの条件を確認する。
- インストール後は、PowerShell を開き直してから、確認のコマンドを実行する。

## 4. フォルダー構成と起動の流れ

```
raisetech/
├── backend/            Spring Boot（Java）
├── frontend/           React + TypeScript + Vite
├── docker-compose.yml  PostgreSQL
├── mock/               画面モック（HTML / CSS / JavaScript）。React 化するときの見本
└── docs/               設計書
```

開発中は、次の3つを起動する（Spring Boot と画面は、それぞれ別のターミナルで）。

初回だけ、`.env.example` を `.env` にコピーして `POSTGRES_PASSWORD` を自分の値に変え、`frontend/` で `npm install` を実行する。

```powershell
copy .env.example .env        # 初回のみ。パスワードを書き換える
docker compose up -d          # PostgreSQL を起動
cd backend; .\mvnw.cmd spring-boot:run   # Spring Boot を起動（localhost:8080）
cd frontend; npm run dev      # 画面を起動（localhost:5173）
```

- Maven ラッパーは、Windows の PowerShell では `.\mvnw.cmd`、macOS / Linux では `./mvnw` を使う。
- ブラウザで `http://localhost:5173` を開くと、画面が表示される。
- DB のパスワードなどの秘密情報は `.env` に書き、Git には入れない（`.gitignore` で除外済み）。Docker と、`backend/` で起動した Spring Boot の両方が、このファイルを読む。
- DB につながったかは、`http://localhost:8080/actuator/health` で確認できる（`db` が `UP` なら成功）。テーブルは、起動時に Flyway が `backend/src/main/resources/db/migration` の SQL から作る。
- DB を止めるときは `docker compose stop`（データは残る）。`docker compose down -v` はデータが消えるので使わない。
