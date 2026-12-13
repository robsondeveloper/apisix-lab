import { clicar, estadoInicial, expect, semViolacoes, test } from './apoio';

const ROTAS = ['/', '/rotas', '/balanceamento', '/plugins', '/canary', '/limites', '/autenticacao', '/opa', '/resiliencia', '/metricas', '/console'];

test.describe('Acessibilidade no navegador (axe com contraste)', () => {
  test.beforeAll(async ({ request }) => estadoInicial(request));

  for (const rota of ROTAS) {
    test(`${rota} sem violações`, async ({ page }) => {
      await page.goto(rota);
      await expect(page.locator('main h1')).toBeVisible();
      // espera os dados da tela (o terminal registra a primeira chamada); o console só chama ao enviar
      if (rota !== '/console') await expect(page.locator('app-terminal-dock .entrada').first()).toBeVisible();
      await semViolacoes(page);
    });
  }

  test('rajada, tabelas e decisão na tela não têm violações', async ({ page }) => {
    await page.goto('/limites');
    await clicar(page, 'Disparar');
    await expect(page.locator('main app-rajada-resumo')).toBeVisible();
    await semViolacoes(page);

    await page.goto('/opa');
    await clicar(page, 'Testar as 12 combinações');
    await expect(page.locator('main table caption', { hasText: 'Status em /opa/pedidos/1' })).toBeVisible();
    await clicar(page, 'Enviar');
    await expect(page.locator('main app-resposta-gateway')).toBeVisible();
    await semViolacoes(page);
  });
});
