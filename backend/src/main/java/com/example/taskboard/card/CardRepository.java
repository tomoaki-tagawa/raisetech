package com.example.taskboard.card;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * cards テーブルへの窓口。
 * JpaRepository を継承するだけで、findAll()（全件取得）や save()（保存）などが使えるようになる。
 * 「Card のテーブルで、主キーの型は Long」という意味。
 */
public interface CardRepository extends JpaRepository<Card, Long> {

	// 「いま、カードの並びを変更中」の札を取る。取れるまで待ち、トランザクションが終わると自動で戻る。
	// 並びを変える処理（登録・編集・移動・削除・並び替え）を、1 つずつ順番に実行するために使う。
	// 札は 1 枚だけ（移動は 2 つの列にまたがるので、列ごとに分けると取る順番でデッドロックし得る）。
	// 結果の値（pg_advisory_xact_lock は何も返さない）は使わないので、固定の 1 を返す形にしている。
	@Query(value = "select 1 from (select pg_advisory_xact_lock(727401)) as locked", nativeQuery = true)
	int lockBoard();

	// 指定した列の「次の position」（末尾）。カードがなければ 0
	@Query("select coalesce(max(c.position), -1) + 1 from Card c where c.status = :status")
	int nextPosition(@Param("status") String status);

	// 同じ列で、position が指定より大きいカードを、1つずつ前へ詰める（削除のあとに使う）
	@Modifying
	@Query("update Card c set c.position = c.position - 1 where c.status = :status and c.position > :position")
	void closeGap(@Param("status") String status, @Param("position") int position);

	// 指定した列のカードを、順番どおりに取る（position が同じなら id の順）
	List<Card> findByStatusOrderByPositionAscIdAsc(String status);
}
