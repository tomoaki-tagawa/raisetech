import { useEffect, useRef, useState } from 'react';
import { createCard, ValidationError } from '../api';
import type { Card, Priority, Status } from '../types';

type Props = {
  // 追加先の列。null のときは閉じている
  status: Status | null;
  columnTitle: string;
  onClose: () => void;
  onCreated: (card: Card) => void;
};

// 項目名ごとのエラー文（API の errors を、項目の下に出すために使う）
type Errors = Partial<Record<string, string>>;

// カード追加フォーム（ポップアップ）
export function AddCardDialog({ status, columnTitle, onClose, onCreated }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [priority, setPriority] = useState<Priority>('medium');
  const [dueDate, setDueDate] = useState('');
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState('');
  const [sending, setSending] = useState(false);
  // 送信中の目印。state は描き直しまで変わらないので、連打を止めるために ref も使う
  const sendingRef = useRef(false);

  // 列が選ばれたら開く（前回の入力とエラーは消す）。null に戻ったら閉じる
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (status) {
      setTitle('');
      setDescription('');
      setPriority('medium');
      setDueDate('');
      setErrors({});
      setFormError('');
      setSending(false);
      sendingRef.current = false;
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [status]);

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault();
    if (!status || sendingRef.current) return;

    // 前後の空白を削る。空白だけなら、API を呼ばずに止める
    const trimmed = title.trim();
    if (trimmed === '') {
      setErrors({ title: 'タイトルを入力してください' });
      return;
    }

    sendingRef.current = true;
    setSending(true);
    setErrors({});
    setFormError('');
    try {
      const card = await createCard({
        title: trimmed,
        description: description === '' ? null : description,
        priority,
        dueDate: dueDate === '' ? null : dueDate,
        status,
      });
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
    // Esc や「キャンセル」で閉じたときも、親の状態を合わせる
    <dialog ref={dialogRef} className="dialog" onClose={onClose}>
      <form className="dialog-form" onSubmit={handleSubmit} noValidate>
        <h2 className="dialog-title">
          🎀 カードを追加 <span className="dialog-column">{columnTitle}</span>
        </h2>

        <label className="field">
          <span className="field-label">
            タイトル <em className="required">必須</em>
          </span>
          <input
            type="text"
            maxLength={50}
            placeholder="例：英単語を覚える"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
          />
          {errors.title && <span className="field-error" role="alert">{errors.title}</span>}
        </label>

        <label className="field">
          <span className="field-label">説明</span>
          <textarea
            maxLength={500}
            rows={3}
            placeholder="くわしいことをメモ（任意）"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
          {errors.description && <span className="field-error" role="alert">{errors.description}</span>}
        </label>

        <div className="field-row">
          <label className="field">
            <span className="field-label">優先度</span>
            <select value={priority} onChange={(e) => setPriority(e.target.value as Priority)}>
              <option value="high">高</option>
              <option value="medium">中</option>
              <option value="low">低</option>
            </select>
            {errors.priority && <span className="field-error" role="alert">{errors.priority}</span>}
          </label>

          <label className="field">
            <span className="field-label">期限</span>
            <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
            {errors.dueDate && <span className="field-error" role="alert">{errors.dueDate}</span>}
          </label>
        </div>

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
    </dialog>
  );
}
