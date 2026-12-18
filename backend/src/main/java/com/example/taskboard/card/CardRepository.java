package com.example.taskboard.card;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * cards テーブルへの窓口。
 * JpaRepository を継承するだけで、findAll()（全件取得）や save()（保存）などが使えるようになる。
 * 「Card のテーブルで、主キーの型は Long」という意味。
 */
public interface CardRepository extends JpaRepository<Card, Long> {

	// 指定した列の「次の position」（末尾）。カードがなければ 0
	@Query("select coalesce(max(c.position), -1) + 1 from Card c where c.status = :status")
	int nextPosition(@Param("status") String status);
}
