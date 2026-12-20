import { useEffect, useRef, useState } from 'react';
import { NotFoundError, updateCard, ValidationError } from '../api';
import type { Card } from '../types';
import { CardFields, toPayload } from './CardFields';
import type { Errors, FormValues } from './CardFields';

type Props = {
  // 編集中のカード。null のときは閉じている
  card: Card | null;
  onClose: () => void;
  onUpdated: (card: Card) => void;
};

// カード編集フォーム（ポップアップ）。追加フォームと同じ入力欄を、いまの値を入れて開く
export function EditCardDialog({ card, onClose, onUpdated }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [values, setValues] = useState<FormValues>({
    title: '',
    description: '',
    priority: 'medium',
    dueDate: '',
  });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState('');
  const [sending, setSending] = useState(false);
  // 送信中の目印。state は描き直しまで変わらないので、連打を止めるために ref も使う
  const sendingRef = useRef(false);

  // カードが選ばれたら、そのカードの値を入れて開く（前回の入力とエラーは消す）。null に戻ったら閉じる
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (card) {
      setValues({
        title: card.title,
        description: card.description ?? '',
        priority: card.priority,
        dueDate: card.dueDate ?? '',
      });
      setErrors({});
      setFormError('');
      setSending(false);
      sendingRef.current = false;
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [card]);

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    if (!card || sendingRef.current) return;

    // 前後の空白を削る。空白だけなら、API を呼ばずに止める
    const payload = toPayload(values);
    if (payload.title === '') {
      setErrors({ title: 'タイトルを入力してください' });
      return;
    }

    sendingRef.current = true;
    setSending(true);
    setErrors({});
    setFormError('');
    try {
      const updated = await updateCard(card.id, payload);
      onUpdated(updated);
    } catch (error: unknown) {
      if (error instanceof ValidationError) {
        // 項目ごとのメッセージを、入力欄の下に出す
        const next: Errors = {};
        for (const { field, message } of error.errors) next[field] = message;
        setErrors(next);
        if (error.errors.length === 0) setFormError(error.message);
      } else if (error instanceof NotFoundError) {
        setFormError('🥺 このカードは見つかりませんでした。ページを読み込み直してね。');
      } else {
        console.error(error);
        setFormError('🥺 サーバーにつながりませんでした。しばらくしてからもう一度ためしてね。');
      }
      // 開いたまま、入力は残して、もう一度押せるようにする
      sendingRef.current = false;
      setSending(false);
    }
  }

  return (
    // Esc や「キャンセル」で閉じたときも、親の状態を合わせる
    <dialog ref={dialogRef} className="dialog" onClose={onClose}>
      <form className="dialog-form" onSubmit={handleSubmit} noValidate>
        <h2 className="dialog-title">✏ カードを編集</h2>

        <CardFields
          values={values}
          errors={errors}
          onChange={(change) => setValues((current) => ({ ...current, ...change }))}
        />

        {formError && <p className="form-error" role="alert">{formError}</p>}

        <div className="dialog-buttons">
          <button type="button" className="btn btn-cancel" onClick={onClose}>
            キャンセル
          </button>
          <button type="submit" className="btn btn-add" disabled={sending}>
            {sending ? '保存中…' : '保存'}
          </button>
        </div>
      </form>
    </dialog>
  );
}
