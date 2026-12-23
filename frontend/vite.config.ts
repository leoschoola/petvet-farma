/// <reference types="vitest/config" />
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: { port: 5173 },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/setupTests.ts'],
    // Os testes do Playwright ficam em e2e/ e rodam pelo próprio Playwright, não pelo Vitest.
    include: ['src/**/*.test.{ts,tsx}'],
  },
});
