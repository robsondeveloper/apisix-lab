import AxeBuilder from '@axe-core/playwright';
import { expect, test as base, type APIRequestContext, type Locator, type Page } from '@playwright/test';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

/** Todo teste falha se a página registrar erro no console do navegador. */
export const test = base.extend<{ errosConsole: string[] }>({
  errosConsole: [
    async ({ page }, use) => {
      const erros: string[] = [];
      page.on('pageerror', (e) => erros.push(e.message));
      page.on('console', (m) => {
        // Respostas 4xx/5xx que a própria tela explica (401, 403, 429 do gateway) também viram "error" no
        // console do Chromium; só contam os erros de script.
        if (m.type() === 'error' && !m.text().startsWith('Failed to load resource')) erros.push(m.text());
      });
      await use(erros);
      expect(erros, 'erros no console do navegador').toEqual([]);
    },
    { auto: true },
  ],
});
export { expect };

const RAIZ = fileURLToPath(new URL('../..', import.meta.url));

/** docker compose na raiz do repositório (pausar o whoami-v2, reiniciar o APISIX). */
export function compose(...args: string[]): string {
  return execFileSync('docker', ['compose', ...args], { cwd: RAIZ, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
}

/** Solta o whoami-v2 se estiver pausado (sem erro quando não está). */
export function soltarV2(): void {
  try {
    compose('unpause', 'whoami-v2');
  } catch {
    // não estava pausado
  }
}

/**
 * O controle de um <label class="campo"> pelo texto do rótulo. (getByLabel não serve para <select> dentro do
 * <label>: o nome acessível inclui o texto das opções.)
 */
export function campo(page: Page, rotulo: string): Locator {
  return page
    .locator('main label.campo')
    .filter({ has: page.locator('span', { hasText: new RegExp(`^${rotulo.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`) }) })
    .locator('select, input, textarea');
}

/** Clica num botão de <main> pelo nome acessível exato. */
export async function clicar(page: Page, nome: string): Promise<void> {
  await page.locator('main').getByRole('button', { name: nome, exact: true }).click();
}

/** O painel <section> cujo título (h2) é este. */
export function painel(page: Page, titulo: string | RegExp): Locator {
  return page.locator('main section.painel').filter({ has: page.getByRole('heading', { level: 2, name: titulo }) });
}

/** A resposta do gateway mais recente na tela. */
export function respostaGateway(page: Page): Locator {
  return page.locator('main app-resposta-gateway').last();
}

/** Volta as rotas e upstreams editáveis ao estado da preparação (cada tela começa do padrão). */
export async function estadoInicial(request: APIRequestContext): Promise<void> {
  soltarV2();
  const passos: [string, string, unknown?][] = [
    ['post', '/v1/sistema/preparar'],
    ['put', '/v1/balanceamento', { tipo: 'roundrobin', pesoV1: 1, pesoV2: 1, chave: 'remote_addr', healthCheckAtivo: false, healthCheckPassivo: false }],
    ['put', '/v1/limites', { plugin: 'limit-count', politica: 'local', quantidade: 5, janelaSegundos: 60 }],
    ['put', '/v1/autenticacao', { modo: 'key-auth', esconderCredencial: true }],
    ['put', '/v1/canary', { modo: 'peso', pesoV2: 10, upstreamAtivo: 'v1', espelho: false }],
    ['put', '/v1/resiliencia', { timeoutSegundos: 1, retries: 0, disjuntor: true, falhas: 3, maxDisjuntorSegundos: 10, codigoDisjuntor: 503 }],
    ['post', '/v1/opa/politica/restaurar'],
    ['put', '/v1/metricas/logger', { ativo: false }],
    ['delete', '/v1/receptor'],
  ];
  for (const [metodo, caminho, data] of passos) {
    const resposta = await request.fetch(caminho, { method: metodo.toUpperCase(), data });
    expect(resposta.status(), `${metodo.toUpperCase()} ${caminho}`).toBe(200);
  }
}

/** A última entrada do terminal tem ao menos uma linha de CLI equivalente. */
export async function terminalComCli(page: Page): Promise<void> {
  const cli = page.locator('app-terminal-dock .cmd__texto').first();
  await expect(cli).toBeVisible();
  await expect(cli).toHaveText(/(curl|docker|etcdctl|valkey-cli) /);
}

/** axe-core no navegador de verdade (com contraste de cores): WCAG 2.0, 2.1 e 2.2 A/AA e boas práticas. */
export async function semViolacoes(page: Page): Promise<void> {
  const resultado = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'])
    .analyze();
  const violacoes = resultado.violations.map(
    (v) => `${v.id} (${v.impact}) x${v.nodes.length}: ${v.nodes.slice(0, 3).map((n) => n.target.join(' ')).join(' | ')}`,
  );
  expect(violacoes, `violações do axe em ${page.url()}`).toEqual([]);
}
