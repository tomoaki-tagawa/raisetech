package com.example.taskboard.card;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * cards テーブルへの窓口。
 * 中身は空でよい。JpaRepository を継承するだけで、findAll()（全件取得）などが使えるようになる。
 * 「Card のテーブルで、主キーの型は Long」という意味。
 */
public interface CardRepository extends JpaRepository<Card, Long> {
}
