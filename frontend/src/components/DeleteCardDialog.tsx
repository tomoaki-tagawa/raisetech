import { useLayoutEffect, useRef, useState } from 'react';
import { deleteCard, NotFoundError } from '../api';
import type { Card } from '../types';

type Props = {
  // 削除を確認中のカード。null のときは閉じている
  card: Card | null;
  onClose: () => void;
  onDeleted: (card: Card) => void;
};

// 削除の確認（ポップアップ）。誤操作を防ぐため、削除の前に必ず出す。
// 外側は <dialog> を開け閉めするだけ。エラー・送信中の状態は、中の DeleteCardConfirm が持つ。
// カードが選ばれるたびに key で作り直すので、前回のエラーは自動で消える
export function DeleteCardDialog({ card, onClose, onDeleted }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  // カードが選ばれたら開く。null に戻ったら閉じる（ブラウザの <dialog> を操作する処理）
  useLayoutEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (card) {
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [card]);

  return (
    // Esc や「キャンセル」で閉じたときも、親の状態を合わせる
    <dialog ref={dialogRef} className="dialog dialog-small" onClose={onClose}>
      {card && <DeleteCardConfirm key={card.id} card={card} onClose={onClose} onDeleted={onDeleted} />}
    </dialog>
  );
}

type ConfirmProps = {
  card: Card;
  onClose: () => void;
  onDeleted: (card: Card) => void;
};

// 確認の中身（開くたびに、まっさらな状態で作られる）
function DeleteCardConfirm({ card, onClose, onDeleted }: ConfirmProps) {
  const [formError, setFormError] = useState('');
  const [sending, setSending] = useState(false);
  // 送信中の目印。state は描き直しまで変わらないので、連打を止めるために ref も使う
  const sendingRef = useRef(false);

  async function handleDelete() {
    if (sendingRef.current) return;
    sendingRef.current = true;
    setSending(true);
    setFormError('');
    try {
      await deleteCard(card.id);
      onDeleted(card);
    } catch (error: unknown) {
      if (error instanceof NotFoundError) {
        // すでに消えている。目的は達成されているので、成功と同じに扱う
        onDeleted(card);
        return;
      }
      console.error(error);
      setFormError('🥺 サーバーにつながりませんでした。しばらくしてからもう一度ためしてね。');
      sendingRef.current = false;
      setSending(false);
    }
  }

  return (
    <div className="dialog-form">
      <h2 className="dialog-title">🗑 このカードを削除しますか？</h2>
      <p className="delete-target">{card.title}</p>
      <p className="delete-note">削除すると元に戻せません。</p>
      {formError && <p className="form-error" role="alert">{formError}</p>}
      <div className="dialog-buttons">
        <button type="button" className="btn btn-cancel" onClick={onClose}>
          キャンセル
        </button>
        <button type="button" className="btn btn-danger" disabled={sending} onClick={handleDelete}>
          {sending ? '削除中…' : '削除する'}
        </button>
      </div>
    </div>
  );
}
