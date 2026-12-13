import { campo, clicar, compose, estadoInicial, expect, painel, respostaGateway, soltarV2, terminalComCli, test } from './apoio';

// Um teste por critério de aceite (labs-spec/03-apisix-lab.md, seção 10, e os comuns que a interface alcança).

test.beforeEach(async ({ request }) => estadoInicial(request));

test('preparar é idempotente: na segunda vez, todos os passos dizem JA_EXISTIA', async ({ page, request }) => {
  const segunda = await (await request.post('/v1/sistema/preparar')).json();
  const situacoes = new Set(segunda.dados.passos.map((p: { situacao: string }) => p.situacao));
  expect([...situacoes]).toEqual(['JA_EXISTIA']);

  await page.goto('/');
  await clicar(page, 'Preparar');
  await expect(page.locator('main')).toContainText('0 criados, 0 atualizados');
  await terminalComCli(page);
});

test('rota criada pela tela responde pelo gateway na hora e aparece no etcd com o mesmo JSON', async ({ page, request }) => {
  try {
    await page.goto('/rotas');
    await page.getByLabel('Id', { exact: true }).fill('teste-e2e');
    await page.getByLabel('uri', { exact: true }).fill('/anything/*');
    await clicar(page, 'Gravar rota');
    await expect(page.locator('main .ok-msg')).toContainText('Rota teste-e2e gravada');
    await expect(page.locator('main .resultado')).toContainText('/apisix/routes/teste-e2e');

    // o que foi enviado está, campo a campo, no valor lido direto do etcd
    const enviado = JSON.parse(await page.locator('app-visor-json', { hasText: 'JSON enviado' }).locator('pre').innerText());
    const etcd = JSON.parse(await page.locator('app-visor-json', { hasText: 'Valor no etcd' }).locator('pre').innerText());
    for (const [campo, valor] of Object.entries(enviado)) expect(etcd[campo], campo).toEqual(valor);
    await terminalComCli(page);

    // sem reload: o caminho de teste já vem preenchido
    await expect(page.getByLabel('Caminho', { exact: true })).toHaveValue('/anything/1');
    await clicar(page, 'Enviar');
    await expect(respostaGateway(page).locator('.status-http')).toHaveText('200');
    await expect(respostaGateway(page)).toContainText('veio do upstream');

    await page.getByRole('button', { name: 'Apagar teste-e2e', exact: true }).click();
    await expect(page.locator('main .ok-msg')).toContainText('Rota teste-e2e apagada');
    await clicar(page, 'Enviar');
    await expect(respostaGateway(page).locator('.status-http')).toHaveText('404');
    await expect(respostaGateway(page)).toContainText('respondida pelo próprio APISIX');
  } finally {
    await request.delete('/v1/rotas/teste-e2e');
  }
});

test('queda do whoami-v2 é absorvida com health check ativo e ele volta sozinho', async ({ page }) => {
  test.setTimeout(120_000);
  const nos = painel(page, 'Estado dos nós (Control API)');
  const rajada = page.locator('main app-rajada-resumo');
  try {
    await page.goto('/balanceamento');
    await page.getByLabel('Health check ativo (GET /health a cada 1 s)').check();
    await clicar(page, 'Aplicar');
    await expect(page.locator('main .ok-msg')).toBeVisible();
    await clicar(page, 'Disparar 20');
    await expect(rajada.locator('.barra dt')).toHaveText(['v1', 'v2']);
    await clicar(page, 'Acompanhar os nós');
    await expect(nos.locator('tbody tr')).toHaveCount(2);

    compose('pause', 'whoami-v2');
    await expect(nos.locator('tr', { hasText: 'whoami-v2:80' })).toContainText('unhealthy', { timeout: 20_000 });
    await clicar(page, 'Disparar 20');
    await expect(rajada).toContainText('200 × 20');
    await expect(rajada.locator('.barra dt')).toHaveText(['v1']);

    compose('unpause', 'whoami-v2');
    await expect(nos.locator('tr', { hasText: 'whoami-v2:80' }).locator('.badge')).toHaveText('healthy', { timeout: 20_000 });
    await clicar(page, 'Disparar 20');
    await expect(rajada.locator('.barra dt')).toHaveText(['v1', 'v2']);
  } finally {
    soltarV2();
  }
});

test('rate limit devolve 429 com X-RateLimit-*; com redis, o contador aparece no Valkey', async ({ page }) => {
  await page.goto('/limites');
  await page.getByLabel('redis (Valkey)').check();
  await page.getByLabel('Requisições', { exact: true }).fill('3');
  await clicar(page, 'Aplicar');
  await expect(page.locator('main .ok-msg')).toContainText('limit-count');

  await clicar(page, 'Disparar');
  const tabela = painel(page, 'Rajada').locator('table');
  await expect(tabela.locator('tbody tr')).toHaveCount(10);
  await expect(page.locator('main app-rajada-resumo')).toContainText('429 ×');
  await expect(tabela.locator('tbody tr').first()).toContainText('3'); // X-RateLimit-Limit
  await expect(tabela.locator('tbody tr').last()).toContainText('429');

  const valkey = painel(page, 'Contadores no Valkey');
  await expect(valkey.locator('tbody tr').first()).toContainText('plugin-limit-count:v1:/apisix/routes/lab-limites');
  await terminalComCli(page);
});

test('key-auth, jwt-auth e openid-connect funcionam e o upstream recebe a identidade', async ({ page }) => {
  test.setTimeout(90_000);
  const status = respostaGateway(page).locator('.status-http');
  const plugin = campo(page, 'Plugin');
  const credencial = campo(page, 'Credencial enviada');
  await page.goto('/autenticacao');

  // key-auth (padrão): a chave identifica o consumer lab-ana
  await expect(credencial).toHaveValue('apikey');
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('200');
  await expect(respostaGateway(page).locator('pre')).toContainText(/X-Consumer-Username[\s\S]*lab-ana/);
  await credencial.selectOption('nenhuma');
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('401');

  // jwt-auth: token HS256 do consumer lab-app; vencido dá 401
  await plugin.selectOption('jwt-auth');
  await clicar(page, 'Aplicar');
  await expect(page.locator('main .ok-msg')).toContainText('jwt-auth');
  await clicar(page, 'Gerar');
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('200');
  await expect(respostaGateway(page).locator('pre')).toContainText(/X-Consumer-Username[\s\S]*lab-app/);
  await clicar(page, 'Gerar vencido');
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('401');

  // openid-connect com o Keycloak: claims em X-Userinfo; token de 5 s chega vencido
  await plugin.selectOption('openid-connect');
  await clicar(page, 'Aplicar');
  await expect(page.locator('main .ok-msg')).toContainText('openid-connect');
  await clicar(page, 'Pedir token');
  await expect(page.locator('app-visor-json', { hasText: 'payload do token' })).toContainText('"preferred_username": "ana"');
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('200');
  await expect(respostaGateway(page).locator('pre')).toContainText('X-Userinfo');
  await clicar(page, 'Token de 5 s (já vencido)');
  await expect(page.locator('app-visor-json', { hasText: 'payload do token (vencido)' })).toBeVisible({ timeout: 20_000 });
  await clicar(page, 'Enviar');
  await expect(status).toHaveText('401');
  await expect(respostaGateway(page)).toContainText(/expired/i);
  await terminalComCli(page);
});

test('plugin opa nega e permite conforme a persona, com o motivo exibido', async ({ page }) => {
  await page.goto('/opa');
  await clicar(page, 'Enviar');
  const resultado = page.locator('main .resultado', { hasText: 'Decisão do OPA' });
  await expect(resultado).toContainText('deny');
  await expect(resultado).toContainText('carla (cliente) não pode DELETE em pedidos');
  await expect(respostaGateway(page).locator('.status-http')).toHaveText('403');

  await campo(page, 'Persona').selectOption('bruno');
  await campo(page, 'Método').selectOption('POST');
  await clicar(page, 'Enviar');
  await expect(resultado).toContainText('allow');
  await expect(respostaGateway(page).locator('.status-http')).toHaveText('200');
  await expect(respostaGateway(page).locator('pre')).toContainText(/X-Usuario[\s\S]*bruno/);
  await terminalComCli(page);
});

test('traffic-split por peso e por cabeçalho; cópias espelhadas chegam ao painel', async ({ page }) => {
  const rajada = page.locator('main app-rajada-resumo');
  await page.goto('/canary');
  await expect(page.locator('main')).toContainText('SSE conectado');

  // peso: 10% na v2, rodízio ponderado
  await campo(page, 'Quantas').fill('50');
  await clicar(page, 'Disparar');
  await expect(rajada.locator('.barra', { hasText: 'v1' })).toContainText('45 (90%)');
  await expect(rajada.locator('.barra', { hasText: 'v2' })).toContainText('5 (10%)');

  // cabeçalho: só quem manda X-Canary: sim vai à v2
  await campo(page, 'Modo').selectOption('cabecalho');
  await clicar(page, 'Aplicar');
  await campo(page, 'Quantas').fill('10');
  await page.getByLabel('com X-Canary: sim').check();
  await clicar(page, 'Disparar');
  await expect(rajada.locator('.barra dt')).toHaveText(['v2']);
  await page.getByLabel('com X-Canary: sim').uncheck();
  await clicar(page, 'Disparar');
  await expect(rajada.locator('.barra dt')).toHaveText(['v1']);

  // espelho: a cópia chega ao backend e aparece pelo SSE, sem mudar a resposta
  await page.getByLabel('Espelhar para o backend (proxy-mirror)').check();
  await clicar(page, 'Aplicar');
  await clicar(page, 'Disparar');
  await expect(rajada).toContainText('200 × 10');
  await expect(painel(page, 'Cópias espelhadas').locator('tbody tr').first()).toContainText('GET /canary/');
});

test('timeout e circuit breaker observáveis; métricas por rota e status; logs em lote', async ({ page }) => {
  test.setTimeout(90_000);
  await page.goto('/resiliencia');
  await clicar(page, 'GET /resiliencia/delay/3');
  await expect(respostaGateway(page).locator('.status-http')).toHaveText('504');
  await clicar(page, '6 × GET /resiliencia/status/500');
  // As primeiras chegam do upstream (500); depois de 3 falhas (o 504 do timeout também conta), o próprio APISIX
  // responde 503 com o circuito aberto
  const sequencia = page.locator('main app-rajada-resumo .sequencia li');
  await expect(sequencia.first()).toHaveText('500');
  await expect(sequencia.last()).toHaveText('503');

  await page.goto('/metricas');
  await page.getByLabel('Lote (batch_max_size)').fill('5');
  await clicar(page, 'Ligar');
  await expect(page.locator('main .ok-msg')).toContainText('http-logger ligado');
  await clicar(page, 'Gerar tráfego');
  await expect(page.locator('main .ok-msg')).toContainText('15 requisições');
  const metricas = painel(page, 'Por rota (Prometheus)');
  // A tela já espera o refresh_interval (2 s); a nova tentativa cobre uma agregação atrasada
  await expect(async () => {
    await metricas.getByRole('button', { name: 'Atualizar', exact: true }).click();
    await expect(metricas.locator('tbody tr', { hasText: 'lab-resiliencia' })).toBeVisible({ timeout: 2000 });
  }).toPass({ timeout: 20_000 });
  await expect(metricas.locator('thead')).toContainText('504');
  await expect(metricas.locator('thead')).toContainText('404');
  await expect(metricas.locator('tbody tr', { hasText: 'lab-whoami' })).toBeVisible();
  await expect(painel(page, 'Logs (http-logger)').locator('tbody tr', { hasText: 'lab-whoami' }).first()).toBeVisible({
    timeout: 20_000,
  });
  await terminalComCli(page);
});

test('docker compose restart apisix mantém a configuração (etcd com volume)', async ({ page, request }) => {
  test.setTimeout(120_000);
  const rota = { uri: '/anything/reinicio/*', metodos: ['GET'], host: null, upstreamId: 'lab-httpbin', servicoId: null };
  try {
    expect((await request.put('/v1/rotas/teste-reinicio', { data: rota })).status()).toBe(200);
    compose('restart', 'apisix');
    await expect
      .poll(async () => (await (await request.get('/v1/sistema/saude')).json()).dados?.estado, { timeout: 90_000, intervals: [2000] })
      .toBe('ATIVO');

    await page.goto('/rotas');
    await expect(painel(page, 'Cadastrado agora')).toContainText('teste-reinicio');
    await page.getByLabel('Caminho', { exact: true }).fill('/anything/reinicio/1');
    await clicar(page, 'Enviar');
    await expect(respostaGateway(page).locator('.status-http')).toHaveText('200');
  } finally {
    await request.delete('/v1/rotas/teste-reinicio');
  }
});
