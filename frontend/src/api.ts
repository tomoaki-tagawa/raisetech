import type { Card, CardEdit, FieldError, MoveTarget, NewCard, SortKey, Status } from './types';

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

// 入力のルール違反（400）。項目ごとのメッセージを持つ
export class ValidationError extends Error {
  readonly errors: FieldError[];
  constructor(message: string, errors: FieldError[]) {
    super(message);
    this.errors = errors;
  }
}

// カードを1枚追加する。成功したら、サーバーが作ったカード（id や position 入り）を返す
export async function createCard(newCard: NewCard): Promise<Card> {
  const response = await fetch('/api/cards', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(newCard),
  });
  if (response.status === 400) {
    const body: { message: string; errors: FieldError[] } = await response.json();
    throw new ValidationError(body.message, body.errors);
  }
  if (!response.ok) {
    throw new Error(`POST /api/cards が失敗しました: ${response.status}`);
  }
  return response.json();
}

// 「そのカードはもうない」（404）。削除では、目的の「消えている状態」なので、成功と同じに扱う
export class NotFoundError extends Error {}

// カードを1枚削除する。成功（204）なら、何も返さない
export async function deleteCard(id: number): Promise<void> {
  const response = await fetch(`/api/cards/${id}`, { method: 'DELETE' });
  if (response.status === 404) {
    throw new NotFoundError(`カード ${id} は見つかりません`);
  }
  if (!response.ok) {
    throw new Error(`DELETE /api/cards/${id} が失敗しました: ${response.status}`);
  }
}

// カードを、指定した列の指定した位置へ動かす。成功したら、動かしたカードを返す
export async function moveCard(id: number, target: MoveTarget): Promise<Card> {
  const response = await fetch(`/api/cards/${id}/move`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(target),
  });
  if (response.status === 404) {
    throw new NotFoundError(`カード ${id} は見つかりません`);
  }
  if (!response.ok) {
    throw new Error(`PATCH /api/cards/${id}/move が失敗しました: ${response.status}`);
  }
  return response.json();
}

// 列のカードを、指定した基準で並べ替えて保存する。成功したら、その列のカード（新しい position 入り）を返す
export async function sortColumn(status: Status, by: SortKey): Promise<Card[]> {
  const response = await fetch(`/api/columns/${status}/sort`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ by }),
  });
  if (!response.ok) {
    throw new Error(`POST /api/columns/${status}/sort が失敗しました: ${response.status}`);
  }
  const body: { cards: Card[] } = await response.json();
  return body.cards;
}

// カードの4項目（タイトル・説明・優先度・期限）を直す。成功したら、更新後のカードを返す
export async function updateCard(id: number, edit: CardEdit): Promise<Card> {
  const response = await fetch(`/api/cards/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(edit),
  });
  if (response.status === 400) {
    const body: { message: string; errors: FieldError[] } = await response.json();
    throw new ValidationError(body.message, body.errors);
  }
  if (response.status === 404) {
    throw new NotFoundError(`カード ${id} は見つかりません`);
  }
  if (!response.ok) {
    throw new Error(`PUT /api/cards/${id} が失敗しました: ${response.status}`);
  }
  return response.json();
}
