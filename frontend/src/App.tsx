import { useEffect, useRef, useState } from 'react';
import { fetchCards, moveCard, NotFoundError, sortColumn } from './api';
import { AddCardDialog } from './components/AddCardDialog';
import { Column } from './components/Column';
import { DeleteCardDialog } from './components/DeleteCardDialog';
import { EditCardDialog } from './components/EditCardDialog';
import { moveInList } from './moveCard';
import type { Card, SortKey, Status } from './types';

const COLUMNS: { status: Status; title: string }[] = [
  { status: 'todo', title: '💗 未着手' },
  { status: 'doing', title: '💫 作業中' },
  { status: 'done', title: '🌿 完了' },
];

export function App() {
  // state：変わると、React が画面を描き直してくれる値
  const [cards, setCards] = useState<Card[]>([]);
  const [state, setState] = useState<'loading' | 'ready' | 'error'>('loading');
  // 追加フォームを開いている列（null なら閉じている）
  const [addingTo, setAddingTo] = useState<Status | null>(null);
  // 編集中のカード（null なら閉じている）
  const [editingCard, setEditingCard] = useState<Card | null>(null);
  // 削除を確認中のカード（null なら閉じている）
  const [deletingCard, setDeletingCard] = useState<Card | null>(null);

  // いまつかんでいるカードの id（なければ null）
  const [draggingId, setDraggingId] = useState<number | null>(null);
  // 移動を保存している最中か。state は画面用、ref は「今すぐ」の二重実行を防ぐ用
  const [moving, setMoving] = useState(false);
  const movingRef = useRef(false);
  // 移動に失敗したときのメッセージ（null なら出さない）
  const [moveError, setMoveError] = useState<string | null>(null);

  // カードを離したとき。先に画面を動かし、保存に失敗したら元に戻す
  async function handleMove(cardId: number, status: Status, index: number) {
    setDraggingId(null); // 動かすと元のカードが作り直されて、dragend が届かないことがあるので、ここでも消す
    if (movingRef.current) return;
    const before = cards;
    const after = moveInList(before, cardId, status, index);
    if (after === before) return; // 同じ位置に戻しただけ。API は呼ばない

    movingRef.current = true;
    setMoving(true);
    setMoveError(null);
    setCards(after);
    const target = after.find((card) => card.id === cardId);
    try {
      await moveCard(cardId, { status, position: target?.position ?? index });
    } catch (error) {
      console.error(error);
      setCards(before); // 画面を、動かす前に戻す（DB と食い違わせない）
      setMoveError(
        error instanceof NotFoundError
          ? '🥺 このカードは見つかりませんでした。ページを読み込み直してね。'
          : '🥺 サーバーにつながらず、カードを動かせませんでした。もとの位置にもどしたよ。',
      );
    } finally {
      movingRef.current = false;
      setMoving(false);
    }
  }

  // 並び替えが選ばれたとき。先回りはせず、サーバーが並べた結果を、その列だけに反映する
  async function handleSort(status: Status, by: SortKey) {
    if (movingRef.current) return;
    if (cards.filter((card) => card.status === status).length < 2) return; // 動かすものがない
    movingRef.current = true;
    setMoving(true);
    setMoveError(null);
    try {
      const sorted = await sortColumn(status, by);
      const updated = new Map(sorted.map((card) => [card.id, card]));
      setCards((current) => current.map((card) => updated.get(card.id) ?? card));
    } catch (error) {
      console.error(error);
      setMoveError('🥺 サーバーにつながらず、並び替えできませんでした。');
    } finally {
      movingRef.current = false;
      setMoving(false);
    }
  }

  // 画面を開いたときに1回、カードを取ってくる
  useEffect(() => {
    const controller = new AbortController();
    fetchCards(controller.signal)
      .then((result) => {
        setCards(result);
        setState('ready');
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return; // 自分で中断したときは、エラーにしない
        console.error(error);
        setState('error');
      });
    return () => controller.abort();
  }, []);

  return (
    <>
      <header className="app-header">
        <span className="deco deco-1" aria-hidden="true">✨</span>
        <span className="deco deco-2" aria-hidden="true">💖</span>
        <span className="deco deco-3" aria-hidden="true">⭐</span>
        <h1 className="app-title">かわいいタスクボード</h1>
      </header>

      {state === 'loading' && <p className="message">よみこみ中…</p>}

      {state === 'error' && (
        <p className="error-banner" role="alert">
          🥺 サーバーにつながりませんでした。しばらくしてからもう一度ためしてね。
        </p>
      )}

      {moveError && (
        <p className="error-banner error-closable" role="alert">
          <span>{moveError}</span>
          <button type="button" className="error-close" aria-label="とじる" onClick={() => setMoveError(null)}>
            ✕
          </button>
        </p>
      )}

      {state === 'ready' && (
        <main className="board">
          {COLUMNS.map(({ status, title }) => (
            <Column
              key={status}
              status={status}
              title={title}
              cards={cards
                .filter((card) => card.status === status)
                .sort((a, b) => a.position - b.position || a.id - b.id)}
              draggingId={draggingId}
              locked={moving}
              onAdd={setAddingTo}
              onEdit={setEditingCard}
              onDelete={setDeletingCard}
              onSort={handleSort}
              onDragStart={(card) => setDraggingId(card.id)}
              onDragEnd={() => setDraggingId(null)}
              onMove={handleMove}
            />
          ))}
        </main>
      )}

      <AddCardDialog
        status={addingTo}
        columnTitle={COLUMNS.find((column) => column.status === addingTo)?.title ?? ''}
        onClose={() => setAddingTo(null)}
        onCreated={(card) => {
          // API が返したカードを、末尾に足す（画面全体は読み直さない）
          setCards((current) => [...current, card]);
          setAddingTo(null);
        }}
      />

      <EditCardDialog
        card={editingCard}
        onClose={() => setEditingCard(null)}
        onUpdated={(updated) => {
          // 直したカードだけを差し替える（列・順番は変わらない）
          setCards((current) => current.map((card) => (card.id === updated.id ? updated : card)));
          setEditingCard(null);
        }}
      />

      <DeleteCardDialog
        card={deletingCard}
        onClose={() => setDeletingCard(null)}
        onDeleted={(deleted) => {
          // 消したカードを外し、同じ列で後ろにあったカードの position を1つ前へ（DB と同じにそろえる）
          setCards((current) =>
            current
              .filter((card) => card.id !== deleted.id)
              .map((card) =>
                card.status === deleted.status && card.position > deleted.position
                  ? { ...card, position: card.position - 1 }
                  : card,
              ),
          );
          setDeletingCard(null);
        }}
      />
    </>
  );
}
