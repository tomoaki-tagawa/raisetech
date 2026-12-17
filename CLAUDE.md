# 開発のルール

## 一番大事なこと

**main で作業しない。main にコミットしない。main に Push しない。** 変更は、必ずブランチを切って PR（プルリクエスト）で入れる。

## 流れ

1. **Issue を用意する。** 機能追加とバグ修正は Issue 必須（なければ `gh issue create` で作る）。誤字や文書の軽い直しは、Issue なしでよい。
2. **最新の main からブランチを切る。**
   ```
   git switch main
   git pull
   git switch -c feature/12-card-api
   ```
   | 種類 | ブランチ名 | 例 |
   |---|---|---|
   | 機能追加 | `feature/<Issue番号>-<短い説明>` | `feature/12-card-api` |
   | バグ修正 | `fix/<Issue番号>-<短い説明>` | `fix/15-drag-bug` |
   | 文書の軽い直し（Issue なし） | `docs/<短い説明>` | `docs/fix-typo` |
3. **コミットして、そのブランチを Push する。** `git add` はファイルを指定する（`git add -A` や `git add .` は使わない）。
4. **PR を作る。** Issue があれば、本文に `Closes #12` と書く（マージ時に Issue が自動で閉じる）。
5. **ここで止まって、PR の URL を報告する。** マージは、ユーザーに「マージして」と言われたときだけ行う。
   ```
   gh pr merge --squash --delete-branch
   ```
6. **マージ後、手元を main に戻す。**
   ```
   git switch main
   git pull
   ```

## ポート

- 決まったポートで起動する：Spring Boot は 8080、PostgreSQL は 5432。
- ポートが使用中でも、別のポートに変えて起動しない。
- 使用中のときは、まず使っているプロセス（PID、名前、起動時刻）を調べる。
  - 自分がこの作業の中で起動したプロセスなら、停止してよい。
  - このアプリの止め忘れに見える場合は、内容を示して、停止してよいかユーザーに聞く。
  - それ以外、または正体が分からない場合は、停止せずにユーザーに報告する。

## そのほか

- 1 Issue = 1 ブランチ = 1 PR。関係ない変更を混ぜない。
- main は GitHub の Ruleset `protect-main` で保護されている。Push が拒否されたときに、ルールを変更・無効化して通さない。ユーザーに報告する。
