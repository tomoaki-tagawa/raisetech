import type { Card } from './types';

// バックエンドから、全部のカードを取ってくる
export async function fetchCards(signal: AbortSignal): Promise<Card[]> {
  const response = await fetch('/api/cards', { signal });
  // 500 などのエラーでも fetch 自体は成功するので、自分で確かめる
  if (!response.ok) {
    throw new Error(`GET /api/cards が失敗しました: ${response.status}`);
  }
  const body: { cards: Card[] } = await response.json();
  return body.cards;
}
