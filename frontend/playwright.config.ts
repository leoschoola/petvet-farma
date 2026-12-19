import { defineConfig, devices } from '@playwright/test';

/**
 * Testes ponta a ponta (Playwright). Sem prints, vídeos ou trace: só o resultado no terminal.
 *
 * Projetos:
 *  - demo e demo-mobile: front em modo mock, igual à demo publicada. Não precisa de back-end.
 *  - api: front ligado à API Spring real. Só roda com E2E_API=1 e a API no ar em :8080
 *    (cd backend && CORS_ORIGINS=http://localhost:5173,http://localhost:4174 docker compose up --build -d).
 */
const COM_API = process.env.E2E_API === '1';
const PORTA_DEMO = 4173;
const PORTA_API = 4174;

/** E2E_DEMO_URL aponta para um site já no ar (ex.: build de produção) em vez de subir o Vite. */
const DEMO_URL = process.env.E2E_DEMO_URL ?? `http://localhost:${PORTA_DEMO}`;

export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: 0,
  workers: process.env.CI ? 2 : 4,
  timeout: 30_000,
  expect: { timeout: 7_000 },
  reporter: [['list']],
  use: {
    locale: 'pt-BR',
    screenshot: 'off',
    video: 'off',
    trace: 'off',
  },
  projects: [
    {
      name: 'demo',
      testMatch: ['comum/**/*.spec.ts'],
      use: { ...devices['Desktop Chrome'], baseURL: DEMO_URL },
    },
    {
      // Mobile first: os mesmos fluxos num celular pegam bugs de layout e de toque.
      name: 'demo-mobile',
      testMatch: ['comum/**/*.spec.ts', 'mobile/**/*.spec.ts'],
      use: { ...devices['Pixel 7'], baseURL: DEMO_URL },
    },
    ...(COM_API
      ? [
          {
            name: 'api',
            testMatch: ['comum/**/*.spec.ts'],
            use: { ...devices['Desktop Chrome'], baseURL: `http://localhost:${PORTA_API}` },
          },
        ]
      : []),
  ],
  webServer: [
    ...(process.env.E2E_DEMO_URL
      ? []
      : [
          {
            command: `npx vite --mode mock --port ${PORTA_DEMO} --strictPort`,
            url: `http://localhost:${PORTA_DEMO}`,
            reuseExistingServer: !process.env.CI,
            timeout: 120_000,
          },
        ]),
    ...(COM_API
      ? [
          {
            command: `npx vite --port ${PORTA_API} --strictPort`,
            url: `http://localhost:${PORTA_API}`,
            reuseExistingServer: !process.env.CI,
            timeout: 120_000,
            env: { VITE_USE_MOCK: 'false', VITE_API_URL: process.env.E2E_API_URL ?? 'http://localhost:8080' },
          },
        ]
      : []),
  ],
});
