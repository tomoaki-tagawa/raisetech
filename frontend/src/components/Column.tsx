import type { Card, Status } from '../types';
import { CardItem } from './CardItem';

type Props = {
  status: Status;
  title: string;
  cards: Card[];
};

// 列1つ。渡されたカードを、上から順に並べる
export function Column({ status, title, cards }: Props) {
  return (
    <section className={`column column-${status}`}>
      <h2 className="column-title">
        {title} <span className="count">{cards.length}</span>
      </h2>
      <div className="cards">
        {cards.length === 0 ? (
          <div className="empty">
            <span className="empty-icon" aria-hidden="true">🌸</span>
            カードはまだありません
          </div>
        ) : (
          cards.map((card) => <CardItem key={card.id} card={card} />)
        )}
      </div>
    </section>
  );
}
