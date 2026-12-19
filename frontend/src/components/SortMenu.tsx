import { useEffect, useRef, useState } from 'react';
import type { SortKey } from '../types';

const OPTIONS: { key: SortKey; label: string }[] = [
  { key: 'priority', label: '優先度順' },
  { key: 'dueDate', label: '期限順' },
  { key: 'title', label: 'タイトル順' },
  { key: 'createdAt', label: '追加順' },
];

type Props = {
  // 保存中は押せない
  locked: boolean;
  // 基準が選ばれたとき
  onSort: (by: SortKey) => void;
};

// 「並び替え ▼」ボタンと、その下に開くメニュー
export function SortMenu({ locked, onSort }: Props) {
  // メニューが開いているか（この部品の中だけの state）
  const [open, setOpen] = useState(false);
  const wrapRef = useRef<HTMLDivElement>(null);

  // 開いている間だけ、「外を押した」「Esc を押した」を見張る
  useEffect(() => {
    if (!open) return;
    const onPointerDown = (event: PointerEvent) => {
      if (!wrapRef.current?.contains(event.target as Node)) setOpen(false);
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('pointerdown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [open]);

  return (
    <div className="sort-wrap" ref={wrapRef}>
      <button
        type="button"
        className="btn btn-sort"
        aria-haspopup="true"
        aria-expanded={open}
        disabled={locked}
        onClick={() => setOpen((current) => !current)}
      >
        並び替え ▼
      </button>
      {open && (
        <div className="sort-menu">
          {OPTIONS.map(({ key, label }) => (
            <button
              key={key}
              type="button"
              onClick={() => {
                setOpen(false);
                onSort(key);
              }}
            >
              {label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
