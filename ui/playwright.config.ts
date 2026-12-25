import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './tests',
  use: {
    baseURL: process.env.TOMATO_UI_BASE_URL ?? 'http://127.0.0.1:8080',
    browserName: 'chromium',
    channel: process.env.TOMATO_UI_BROWSER_CHANNEL,
  },
})
