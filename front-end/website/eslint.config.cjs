const angular = require('@angular-eslint/eslint-plugin');
const template = require('@angular-eslint/eslint-plugin-template');
const [typescriptRules, templateRules] = require('./.eslintrc.json').overrides;

module.exports = [
  { ignores: ['projects/**'] },
  {
    files: ['**/*.ts'],
    languageOptions: {
      parser: require('@typescript-eslint/parser'),
      parserOptions: { project: ['tsconfig.json'] },
    },
    plugins: { '@angular-eslint': angular },
    processor: template.processors['extract-inline-html'],
    rules: { ...angular.configs.recommended.rules, ...typescriptRules.rules },
  },
  {
    files: ['**/*.html'],
    languageOptions: { parser: require('@angular-eslint/template-parser') },
    plugins: { '@angular-eslint/template': template },
    rules: { ...template.configs.recommended.rules, ...templateRules.rules },
  },
];
