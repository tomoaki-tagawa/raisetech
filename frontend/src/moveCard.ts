import type { Card, Status } from './types';

// 画面側で、カードを動かしたあとの順番を作る関数（バックエンドの CardService.move と同じ手順）。
// 「取り除く → 差し込む → 振り直す」。元の配列は変えず、新しい配列を返す。
// index は「動かすカードを取り除いたあとの、移動先の列」での位置（0 から。大きすぎれば末尾）。
export function moveInList(cards: Card[], id: number, status: Status, index: number): Card[] {
  const moving = cards.find((card) => card.id === id);
  if (!moving) return cards;

  // 列のカードを、position の順（同じなら id の順）に並べる。動かすカードは除く
  const column = (s: Status) =>
    cards
      .filter((card) => card.status === s && card.id !== id)
      .sort((a, b) => a.position - b.position || a.id - b.id);

  const fromList = column(moving.status);
  const toList = moving.status === status ? fromList : column(status);
  const at = Math.min(Math.max(index, 0), toList.length);

  // 同じ列で、同じ位置に戻しただけなら、何も変えない
  if (moving.status === status && moving.position === at) return cards;

  toList.splice(at, 0, moving);

  // 移動先と元の列を、0, 1, 2, … と振り直す
  const updated = new Map<number, Card>();
  const renumber = (list: Card[], s: Status) =>
    list.forEach((card, i) => updated.set(card.id, { ...card, status: s, position: i }));
  renumber(toList, status);
  if (moving.status !== status) renumber(fromList, moving.status);

  return cards.map((card) => updated.get(card.id) ?? card);
}
