import type { Card, Priority } from '../types';

const PRIORITY_LABEL: Record<Priority, string> = { high: '高', medium: '中', low: '低' };

// "2026-12-20" → "12月20日"
function formatDate(iso: string) {
  const [, month, day] = iso.split('-');
  return `${Number(month)}月${Number(day)}日`;
}

type Props = {
  card: Card;
  // 🗑 が押されたとき
  onDelete: (card: Card) => void;
};

// カード1枚。説明と期限は、値があるときだけ出す
export function CardItem({ card, onDelete }: Props) {
  return (
    <article className="card">
      <div className="card-top">
        <span className={`badge badge-${card.priority}`}>
          優先度 {PRIORITY_LABEL[card.priority]}
        </span>
        <button
          type="button"
          className="delete-btn"
          aria-label={`「${card.title}」を削除`}
          onClick={() => onDelete(card)}
        >
          🗑
        </button>
      </div>
      <h3 className="card-title">{card.title}</h3>
      {card.description && <p className="card-desc">{card.description}</p>}
      {card.dueDate && <p className="card-due">📅 期限 {formatDate(card.dueDate)}</p>}
    </article>
  );
}
