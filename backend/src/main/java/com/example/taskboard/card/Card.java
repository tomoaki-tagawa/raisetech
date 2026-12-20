package com.example.taskboard.card;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * cards テーブルの1行（カード1枚）を、Java で表したもの。
 * 列の名前は自動で対応する（dueDate は due_date、createdAt は created_at）。
 */
@Entity
@Table(name = "cards")
public class Card {

	// 主キー。値は DB が自動で振る
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 50)
	private String title;

	@Column(length = 500)
	private String description;

	@Column(nullable = false, length = 10)
	private String priority;

	// 日付だけ（時刻なし）。期限がないカードは null
	private LocalDate dueDate;

	@Column(nullable = false, length = 10)
	private String status;

	@Column(nullable = false)
	private Integer position;

	// 世界共通の「ある瞬間」。日本時間への変換は、返すときに行う
	// 値は DB（now()）が入れる。@Generated は、INSERT のあとに DB から読み直して Java 側にも入れる指定
	@Generated(event = EventType.INSERT)
	@Column(nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	// JPA が Entity を作るときに使う、引数なしのコンストラクター
	protected Card() {
	}

	// 新しいカードを作るとき用。id と createdAt は DB が決める
	public Card(String title, String description, String priority, LocalDate dueDate, String status, Integer position) {
		this.title = title;
		this.description = description;
		this.priority = priority;
		this.dueDate = dueDate;
		this.status = status;
		this.position = position;
	}

	// 列と位置を書き換える（移動のとき用）。保存は、Service の中で JPA が自動で行う
	public void moveTo(String status, int position) {
		this.status = status;
		this.position = position;
	}

	// タイトル・説明・優先度・期限を書き換える（編集のとき用）。列と位置は変えない
	public void edit(String title, String description, String priority, LocalDate dueDate) {
		this.title = title;
		this.description = description;
		this.priority = priority;
		this.dueDate = dueDate;
	}

	public Long getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public String getPriority() {
		return priority;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public String getStatus() {
		return status;
	}

	public Integer getPosition() {
		return position;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
