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
