import type { Card, Status } from '../types';
import { CardItem } from './CardItem';

type Props = {
  status: Status;
  title: string;
  cards: Card[];
  // 「＋ カード追加」が押されたとき
  onAdd: (status: Status) => void;
  // カードの 🗑 が押されたとき
  onDelete: (card: Card) => void;
};

// 列1つ。渡されたカードを、上から順に並べる
export function Column({ status, title, cards, onAdd, onDelete }: Props) {
  return (
    <section className={`column column-${status}`}>
      <header className="column-header">
        <h2 className="column-title">
          {title} <span className="count">{cards.length}</span>
        </h2>
        <div className="column-actions">
          <button type="button" className="btn btn-add" onClick={() => onAdd(status)}>
            ＋ カード追加
          </button>
        </div>
      </header>
      <div className="cards">
        {cards.length === 0 ? (
          <div className="empty">
            <span className="empty-icon" aria-hidden="true">🌸</span>
            カードはまだありません
          </div>
        ) : (
          cards.map((card) => <CardItem key={card.id} card={card} onDelete={onDelete} />)
        )}
      </div>
    </section>
  );
}
