import { defineConfig, devices } from '@playwright/test';

// Critérios de aceite do apisix-lab conferidos pela interface, num Chromium de verdade.
// O lab precisa estar no ar: docker compose up -d --build (na raiz do repositório).
export default defineConfig({
  testDir: './tests',
  // Os testes mexem nas mesmas rotas e upstreams do APISIX (e pausam o whoami-v2): um de cada vez.
  workers: 1,
  fullyParallel: false,
  timeout: 60_000,
  expect: { timeout: 15_000 },
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env.LAB_URL ?? 'http://localhost:24600',
    locale: 'pt-BR',
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1440, height: 900 } } }],
});
