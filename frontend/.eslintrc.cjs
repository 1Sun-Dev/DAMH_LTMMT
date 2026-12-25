module.exports = {
  root: true,
  env: { browser: true, es2020: true },
  extends: [
    'eslint:recommended',
    'plugin:react/recommended',
    'plugin:react/jsx-runtime',
    'plugin:react-hooks/recommended',
  ],

  parserOptions: { ecmaVersion: 'latest', sourceType: 'module' },
  settings: { react: { version: 'detect' } },
  plugins: ['react-refresh'],
  rules: {
    'react-refresh/only-export-components': ['warn', { allowConstantExport: true }],
    'no-unused-vars': ['warn', { argsIgnorePattern: '^_', varsIgnorePattern: '^_' }],
    'react/prop-types': 'off',
  },
  overrides: [
    {
      // File chạy bằng Node (cấu hình Vite, loader của npm test): có process, không có window
      files: ['vite.config.js', 'testRegister.js', 'postcss.config.js', '.eslintrc.cjs'],
      env: { node: true, browser: false },
    },
    {
      // Component shadcn/ui export kèm biến thể (buttonVariants…) theo thiết kế của thư viện
      files: ['src/components/ui/**'],
      rules: { 'react-refresh/only-export-components': 'off' },
    },
  ],
};
