import { useState } from 'react';
import type { Card, Priority } from '../types';

const PRIORITY_LABEL: Record<Priority, string> = { high: '高', medium: '中', low: '低' };

// "2026-12-20" → "12月20日"
function formatDate(iso: string) {
  const [, month, day] = iso.split('-');
  return `${Number(month)}月${Number(day)}日`;
}

type Props = {
  card: Card;
  // このカードをいま、つかんでいるか（App が覚えている）
  dragging: boolean;
  // 保存中は、次のカードをつかめないようにする
  locked: boolean;
  // ✏ が押されたとき
  onEdit: (card: Card) => void;
  // 🗑 が押されたとき
  onDelete: (card: Card) => void;
  // つかんだとき・離したとき（ドラッグをやめたときも）
  onDragStart: (card: Card) => void;
  onDragEnd: () => void;
};

// カード1枚。説明と期限は、値があるときだけ出す
export function CardItem({ card, dragging, locked, onEdit, onDelete, onDragStart, onDragEnd }: Props) {
  // 元の場所を薄くするための目印。つかんだ「あと」に付ける
  const [placeholder, setPlaceholder] = useState(false);

  const className = ['card', dragging && 'dragging', placeholder && 'drag-placeholder']
    .filter(Boolean)
    .join(' ');

  return (
    <article
      className={className}
      draggable={!locked}
      onDragStart={(event) => {
        // ブラウザに「移動」のドラッグだと伝える（Firefox は setData がないと動かない）
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', String(card.id));
        // dragging はすぐ付ける → 傾いた姿が、マウスに付いてくる写真（ゴースト）になる
        onDragStart(card);
        // 薄くするのは少しあと。同時だと、ゴーストまで薄くなってしまう
        setTimeout(() => setPlaceholder(true), 0);
      }}
      onDragEnd={() => {
        setPlaceholder(false);
        onDragEnd();
      }}
    >
      <div className="card-top">
        <span className={`badge badge-${card.priority}`}>
          優先度 {PRIORITY_LABEL[card.priority]}
        </span>
        <div className="card-actions">
          <button
            type="button"
            className="edit-btn"
            aria-label={`「${card.title}」を編集`}
            disabled={locked}
            onClick={() => onEdit(card)}
          >
            ✏
          </button>
          <button
            type="button"
            className="delete-btn"
            aria-label={`「${card.title}」を削除`}
            onClick={() => onDelete(card)}
          >
            🗑
          </button>
        </div>
      </div>
      <h3 className="card-title">{card.title}</h3>
      {card.description && <p className="card-desc">{card.description}</p>}
      {card.dueDate && <p className="card-due">📅 期限 {formatDate(card.dueDate)}</p>}
    </article>
  );
}
