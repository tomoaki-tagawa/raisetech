import { useEffect, useState } from 'react';
import { fetchCards } from './api';
import { AddCardDialog } from './components/AddCardDialog';
import { Column } from './components/Column';
import { DeleteCardDialog } from './components/DeleteCardDialog';
import type { Card, Status } from './types';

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
  // 削除を確認中のカード（null なら閉じている）
  const [deletingCard, setDeletingCard] = useState<Card | null>(null);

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

      {state === 'ready' && (
        <main className="board">
          {COLUMNS.map(({ status, title }) => (
            <Column
              key={status}
              status={status}
              title={title}
              cards={cards.filter((card) => card.status === status)}
              onAdd={setAddingTo}
              onDelete={setDeletingCard}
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
