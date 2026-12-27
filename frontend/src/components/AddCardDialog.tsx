import { useLayoutEffect, useRef, useState } from 'react';
import { createCard, ValidationError } from '../api';
import type { Card, Status } from '../types';
import { CardFields, toPayload } from './CardFields';
import type { Errors, FormValues } from './CardFields';

type Props = {
  // 追加先の列。null のときは閉じている
  status: Status | null;
  columnTitle: string;
  onClose: () => void;
  onCreated: (card: Card) => void;
};

// 開いたときの入力（空のフォーム）
const EMPTY: FormValues = { title: '', description: '', priority: 'medium', dueDate: '' };

// カード追加フォーム（ポップアップ）。
// 外側は <dialog> を開け閉めするだけ。入力・エラー・送信中の状態は、中の AddCardForm が持つ。
// 列が選ばれるたびに key で AddCardForm を作り直すので、前回の入力とエラーは自動で消える
export function AddCardDialog({ status, columnTitle, onClose, onCreated }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  // 列が選ばれたら開く。null に戻ったら閉じる（ブラウザの <dialog> を操作する処理）
  useLayoutEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (status) {
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [status]);

  return (
    // Esc や「キャンセル」で閉じたときも、親の状態を合わせる
    <dialog ref={dialogRef} className="dialog" onClose={onClose}>
      {status && (
        <AddCardForm
          key={status}
          status={status}
          columnTitle={columnTitle}
          onClose={onClose}
          onCreated={onCreated}
        />
      )}
    </dialog>
  );
}

type FormProps = {
  status: Status;
  columnTitle: string;
  onClose: () => void;
  onCreated: (card: Card) => void;
};

// 追加フォームの中身（開くたびに、まっさらな状態で作られる）
function AddCardForm({ status, columnTitle, onClose, onCreated }: FormProps) {
  const [values, setValues] = useState<FormValues>(EMPTY);
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState('');
  const [sending, setSending] = useState(false);
  // 送信中の目印。state は描き直しまで変わらないので、連打を止めるために ref も使う
  const sendingRef = useRef(false);

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    if (sendingRef.current) return;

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
      const card = await createCard({ ...payload, status });
      onCreated(card);
    } catch (error: unknown) {
      if (error instanceof ValidationError) {
        // 項目ごとのメッセージを、入力欄の下に出す
        const next: Errors = {};
        for (const { field, message } of error.errors) next[field] = message;
        setErrors(next);
        if (error.errors.length === 0) setFormError(error.message);
      } else {
        console.error(error);
        setFormError('🥺 サーバーにつながりませんでした。しばらくしてからもう一度ためしてね。');
      }
      sendingRef.current = false;
      setSending(false);
    }
  }

  return (
    <form className="dialog-form" onSubmit={handleSubmit} noValidate>
      <h2 className="dialog-title">
        🎀 カードを追加 <span className="dialog-column">{columnTitle}</span>
      </h2>

      <CardFields
        values={values}
        errors={errors}
        onChange={(change) => setValues((current) => ({ ...current, ...change }))}
      />

      {errors.status && <p className="field-error" role="alert">{errors.status}</p>}
      {formError && <p className="form-error" role="alert">{formError}</p>}

      <div className="dialog-buttons">
        <button type="button" className="btn btn-cancel" onClick={onClose}>
          キャンセル
        </button>
        <button type="submit" className="btn btn-add" disabled={sending}>
          {sending ? '追加中…' : '追加'}
        </button>
      </div>
    </form>
  );
}
