import type { Priority } from '../types';

// フォームで入力中の4項目（入力欄に出す形。空欄は ''）
export type FormValues = {
  title: string;
  description: string;
  priority: Priority;
  dueDate: string;
};

// 項目名ごとのエラー文（API の errors を、項目の下に出すために使う）
export type Errors = Partial<Record<string, string>>;

// 入力中の値を、API に送る形にする（空の説明・期限は null。タイトルの前後の空白は削る）
export function toPayload(values: FormValues) {
  return {
    title: values.title.trim(),
    description: values.description === '' ? null : values.description,
    priority: values.priority,
    dueDate: values.dueDate === '' ? null : values.dueDate,
  };
}

type Props = {
  values: FormValues;
  errors: Errors;
  // 変わった項目だけを渡す
  onChange: (change: Partial<FormValues>) => void;
};

// タイトル・説明・優先度・期限の入力欄。追加フォームと編集フォームで、同じものを使う
export function CardFields({ values, errors, onChange }: Props) {
  return (
    <>
      <label className="field">
        <span className="field-label">
          タイトル <em className="required">必須</em>
        </span>
        <input
          type="text"
          maxLength={50}
          placeholder="例：英単語を覚える"
          value={values.title}
          onChange={(e) => onChange({ title: e.target.value })}
        />
        {errors.title && <span className="field-error" role="alert">{errors.title}</span>}
      </label>

      <label className="field">
        <span className="field-label">説明</span>
        <textarea
          maxLength={500}
          rows={3}
          placeholder="くわしいことをメモ（任意）"
          value={values.description}
          onChange={(e) => onChange({ description: e.target.value })}
        />
        {errors.description && <span className="field-error" role="alert">{errors.description}</span>}
      </label>

      <div className="field-row">
        <label className="field">
          <span className="field-label">優先度</span>
          <select
            value={values.priority}
            onChange={(e) => onChange({ priority: e.target.value as Priority })}
          >
            <option value="high">高</option>
            <option value="medium">中</option>
            <option value="low">低</option>
          </select>
          {errors.priority && <span className="field-error" role="alert">{errors.priority}</span>}
        </label>

        <label className="field">
          <span className="field-label">期限</span>
          <input
            type="date"
            value={values.dueDate}
            onChange={(e) => onChange({ dueDate: e.target.value })}
          />
          {errors.dueDate && <span className="field-error" role="alert">{errors.dueDate}</span>}
        </label>
      </div>
    </>
  );
}
