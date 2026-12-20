export type Status = 'todo' | 'doing' | 'done';
export type Priority = 'high' | 'medium' | 'low';

// API から返ってくる、カード1枚の形（backend の CardResponse.java と同じ項目）
export type Card = {
  id: number;
  title: string;
  description: string | null;
  priority: Priority;
  dueDate: string | null; // 例: "2026-12-20"
  status: Status;
  position: number;
  createdAt: string; // 例: "2026-12-16T14:20:11+09:00"
};

// 追加フォームから API に送る内容（backend の CreateCardRequest.java と同じ項目）
export type NewCard = {
  title: string;
  description: string | null;
  priority: Priority;
  dueDate: string | null;
  status: Status;
};

// API が 400 で返す、項目ごとのエラー
export type FieldError = { field: string; message: string };

// 移動先の指定（backend の MoveCardRequest.java と同じ項目）
export type MoveTarget = { status: Status; position: number };

// 並び替えの基準（backend の SortCardsRequest.java と同じ値）
export type SortKey = 'priority' | 'dueDate' | 'title' | 'createdAt';

// 編集で API に送る内容（backend の UpdateCardRequest.java と同じ項目。列と位置は含まない）
export type CardEdit = {
  title: string;
  description: string | null;
  priority: Priority;
  dueDate: string | null;
};
