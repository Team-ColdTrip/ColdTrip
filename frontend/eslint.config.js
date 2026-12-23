import js from '@eslint/js'
import vue from 'eslint-plugin-vue'
import globals from 'globals'

export default [
    { ignores: ['dist/**', 'coverage/**', '.vite/**'] },
    js.configs.recommended,
    ...vue.configs['flat/essential'],
    {
        files: ['vite.config.js'],
        languageOptions: {
            globals: globals.node,
        },
    },
    {
        files: ['src/**/*.{js,vue}'],
        languageOptions: {
            globals: globals.browser,
        },
    },
]
