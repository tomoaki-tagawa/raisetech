// ESLint（コードの書き方を自動でチェックする道具）の設定。実行は `npm run lint`。
import js from '@eslint/js';
import { defineConfig, globalIgnores } from 'eslint/config';
import jsxA11y from 'eslint-plugin-jsx-a11y';
import reactHooks from 'eslint-plugin-react-hooks';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default defineConfig([
  // ビルドの出力と、入れた部品は調べない
  globalIgnores(['dist', 'node_modules']),
  {
    files: ['**/*.{ts,tsx}'],
    extends: [
      js.configs.recommended, // JavaScript の基本
      tseslint.configs.recommended, // TypeScript 用
      reactHooks.configs.flat.recommended, // useEffect など Hook の使い方
      jsxA11y.flatConfigs.recommended, // キーボード・読み上げソフトでも使えるか（アクセシビリティ）
    ],
    languageOptions: {
      ecmaVersion: 2022,
      globals: globals.browser,
    },
  },
]);
