import { Fragment, useState } from 'react';
import type { DragEvent } from 'react';
import type { Card, SortKey, Status } from '../types';
import { CardItem } from './CardItem';
import { SortMenu } from './SortMenu';

type Props = {
  status: Status;
  title: string;
  cards: Card[];
  // いまつかんでいるカードの id（なければ null）
  draggingId: number | null;
  // 保存中は、次のカードをつかめない
  locked: boolean;
  // 「＋ カード追加」が押されたとき
  onAdd: (status: Status) => void;
  // カードの ✏ が押されたとき
  onEdit: (card: Card) => void;
  // カードの 🗑 が押されたとき
  onDelete: (card: Card) => void;
  // 並び替えの基準が選ばれたとき
  onSort: (status: Status, by: SortKey) => void;
  onDragStart: (card: Card) => void;
  onDragEnd: () => void;
  // カードをこの列に離したとき。index は、つかんだカードを除いた列での位置
  onMove: (cardId: number, status: Status, index: number) => void;
};

// 列1つ。渡されたカードを、上から順に並べる
export function Column({
  status,
  title,
  cards,
  draggingId,
  locked,
  onAdd,
  onEdit,
  onDelete,
  onSort,
  onDragStart,
  onDragEnd,
  onMove,
}: Props) {
  // いまマウスが指している「入る位置」（この列の上にいなければ null）
  const [dropIndex, setDropIndex] = useState<number | null>(null);

  // ドラッグが終わったら（離した・やめた）、線と明るさを必ず消す。
  // useEffect ではなく、描くときに直す（React 公式の書き方。描き直しが 1 回で済む）
  if (draggingId === null && dropIndex !== null) {
    setDropIndex(null);
  }

  // マウスの高さから、「つかんだカードを除いた列で、何番目に入るか」を決める
  function indexAt(event: DragEvent<HTMLDivElement>): number {
    const others = event.currentTarget.querySelectorAll<HTMLElement>('.card:not(.dragging)');
    for (let i = 0; i < others.length; i++) {
      const rect = others[i].getBoundingClientRect();
      if (event.clientY < rect.top + rect.height / 2) return i;
    }
    return others.length;
  }

  // つかんだカードの列でも、その1枚を除いた並びで考える（線の位置もこれに合わせる）
  const visibleCount = cards.filter((card) => card.id !== draggingId).length;
  let shown = 0;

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
          <SortMenu locked={locked} onSort={(by) => onSort(status, by)} />
        </div>
      </header>
      <div
        className={dropIndex !== null ? 'cards drag-over' : 'cards'}
        onDragOver={(event) => {
          if (draggingId === null) return; // カード以外（ファイルなど）のドラッグは受けない
          event.preventDefault(); // これを呼んだ列だけが、「離していい場所」になる
          event.dataTransfer.dropEffect = 'move';
          setDropIndex(indexAt(event));
        }}
        onDragLeave={(event) => {
          // 列の中の子要素に移っただけなら、線は消さない
          if (!event.currentTarget.contains(event.relatedTarget as Node | null)) {
            setDropIndex(null);
          }
        }}
        onDrop={(event) => {
          if (draggingId === null) return;
          event.preventDefault();
          const index = indexAt(event);
          setDropIndex(null);
          onMove(draggingId, status, index);
        }}
      >
        {cards.length === 0 && dropIndex === null ? (
          <div className="empty">
            <span className="empty-icon" aria-hidden="true">🌸</span>
            カードはまだありません
          </div>
        ) : (
          <>
            {cards.map((card) => {
              const isDragging = card.id === draggingId;
              const line = !isDragging && shown === dropIndex;
              if (!isDragging) shown++;
              return (
                <Fragment key={card.id}>
                  {line && <div className="drop-indicator" />}
                  <CardItem
                    card={card}
                    dragging={isDragging}
                    locked={locked}
                    onEdit={onEdit}
                    onDelete={onDelete}
                    onDragStart={onDragStart}
                    onDragEnd={onDragEnd}
                  />
                </Fragment>
              );
            })}
            {dropIndex !== null && dropIndex >= visibleCount && <div className="drop-indicator" />}
          </>
        )}
      </div>
    </section>
  );
}
