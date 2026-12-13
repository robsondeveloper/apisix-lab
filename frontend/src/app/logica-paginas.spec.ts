import { EspelhoRecebido, LogRecebido } from './core/api/modelos';
import {
  cabecalhosPara,
  credencialDoModo,
  status,
} from './features/autenticacao/autenticacao-page/autenticacao-page';
import { formDoEstado as balanceamentoDoEstado } from './features/balanceamento/balanceamento-page/balanceamento-page';
import { juntarEspelhos } from './features/canary/canary-page/canary-page';
import { corpoInvalido } from './features/console/console-page/console-page';
import { chavesPorTipo } from './features/inicio/inicio-page/inicio-page';
import { caminhoPara, concorrentesPara } from './features/limites/limites-page/limites-page';
import { juntarLogs, linhasPorRota } from './features/metricas/metricas-page/metricas-page';
import { pedidoPlugins } from './features/plugins/plugins-page/plugins-page';
import { caminhoDeTeste, nos, pedidoRota } from './features/rotas/rotas-page/rotas-page';
import { fatias } from './shared/ui/rajada-resumo/rajada-resumo';
import { corpoLegivel } from './shared/ui/resposta-gateway/resposta-gateway';

describe('Lógica das páginas', () => {
  describe('Início', () => {
    it('ordena os tipos do etcd do mais didático ao menos, e os desconhecidos por nome no fim', () => {
      expect(
        chavesPorTipo({ upstreams: 5, zeta: 1, routes: 8, alfa: 2, global_rules: 1 }).map(
          (c) => c.tipo,
        ),
      ).toEqual(['routes', 'upstreams', 'global_rules', 'alfa', 'zeta']);
    });
  });

  describe('Rotas', () => {
    it('manda só o upstream ou só o serviço, e host vazio vira null', () => {
      const base = {
        uri: ' /produtos/* ',
        metodos: ['GET'],
        host: '  ',
        upstreamId: 'lab-httpbin',
        servicoId: 'lab-loja',
      };
      expect(pedidoRota({ ...base, destino: 'upstream' })).toEqual({
        uri: '/produtos/*',
        metodos: ['GET'],
        host: null,
        upstreamId: 'lab-httpbin',
        servicoId: null,
      });
      expect(pedidoRota({ ...base, destino: 'servico', host: 'loja.lab' })).toMatchObject({
        host: 'loja.lab',
        upstreamId: null,
        servicoId: 'lab-loja',
      });
    });

    it('sugere um caminho que casa com a uri', () => {
      expect(caminhoDeTeste('/produtos/*')).toBe('/produtos/1');
      expect(caminhoDeTeste('/exato')).toBe('/exato');
    });

    it('descreve os nós com o peso', () => {
      expect(nos({ 'whoami-v1:80': 3, 'whoami-v2:80': 1 })).toBe(
        'whoami-v1:80 (peso 3), whoami-v2:80 (peso 1)',
      );
    });
  });

  describe('Balanceamento', () => {
    it('lê os pesos pelo nome do nó e usa remote_addr quando não há chave', () => {
      expect(
        balanceamentoDoEstado({
          tipo: 'roundrobin',
          chave: null,
          pesos: { 'whoami-v1:80': 3, 'whoami-v2:80': 1 },
          healthCheckAtivo: true,
          healthCheckPassivo: false,
          nos: [],
        }),
      ).toEqual({
        tipo: 'roundrobin',
        pesoV1: 3,
        pesoV2: 1,
        chave: 'remote_addr',
        healthCheckAtivo: true,
        healthCheckPassivo: false,
      });
    });
  });

  describe('Plugins', () => {
    it('cabeçalho desmarcado vira null', () => {
      expect(
        pedidoPlugins({
          upstreamAtivo: false,
          upstreamNome: 'X-Loja',
          upstreamValor: 'lab',
          respostaAtivo: true,
          respostaNome: ' X-Gateway ',
          respostaValor: 'rota',
          cors: true,
          usarPluginConfig: false,
        }),
      ).toEqual({
        cabecalhoUpstream: null,
        cabecalhoResposta: { nome: 'X-Gateway', valor: 'rota' },
        cors: true,
        usarPluginConfig: false,
      });
    });
  });

  describe('Rajadas e respostas', () => {
    it('calcula as fatias com uma casa decimal, ordenadas pelo nome', () => {
      expect(fatias({ v2: 1, v1: 2 })).toEqual([
        { nome: 'v1', total: 2, pct: 66.7 },
        { nome: 'v2', total: 1, pct: 33.3 },
      ]);
      expect(fatias({})).toEqual([]);
    });

    it('indenta JSON e deixa texto como está', () => {
      expect(corpoLegivel('{"a":1}')).toBe('{\n  "a": 1\n}');
      expect(corpoLegivel('Hostname: v1\n')).toBe('Hostname: v1');
      expect(corpoLegivel(null)).toBe('(sem corpo)');
    });
  });

  describe('Canary', () => {
    const espelho = (momento: string, id: string): EspelhoRecebido => ({
      momento,
      metodo: 'GET',
      caminho: '/canary/',
      cabecalhos: { 'x-request-id': id },
      corpo: null,
    });

    it('junta SSE e leitura sem repetir, mais recentes primeiro', () => {
      const a = espelho('2026-12-13T10:00:00Z', 'a');
      const b = espelho('2026-12-13T10:00:01Z', 'b');
      expect(juntarEspelhos([b], [a, b])).toEqual([b, a]);
    });
  });

  describe('Rate limiting', () => {
    it('limit-count dispara em sequência; limit-req e limit-conn, em paralelo', () => {
      expect(concorrentesPara('limit-count')).toBe(false);
      expect(concorrentesPara('limit-req')).toBe(true);
      expect(concorrentesPara('limit-conn')).toBe(true);
    });

    it('limit-conn segura a conexão com ?wait=', () => {
      expect(caminhoPara('limit-conn')).toBe('/limites/?wait=500ms');
      expect(caminhoPara('limit-count')).toBe('/limites/');
    });
  });

  describe('Autenticação', () => {
    it('monta o cabeçalho de cada credencial', () => {
      expect(cabecalhosPara('apikey', null)).toEqual({ apikey: 'chave-da-ana' });
      expect(cabecalhosPara('basic', null)).toEqual({
        Authorization: 'Basic ' + btoa('ana:senha-ana-123'),
      });
      expect(cabecalhosPara('jwt', 'abc')).toEqual({ Authorization: 'Bearer abc' });
      expect(cabecalhosPara('keycloak', null)).toEqual({});
      expect(cabecalhosPara('nenhuma', 'abc')).toEqual({});
    });

    it('escolhe a credencial que combina com o plugin', () => {
      expect(credencialDoModo('openid-connect')).toBe('keycloak');
      expect(credencialDoModo('jwt-auth')).toBe('jwt');
      expect(credencialDoModo('nenhum')).toBe('nenhuma');
    });

    it('resume a contagem de status', () => {
      expect(status({ '200': 20, '401': 1 })).toBe('200 × 20, 401 × 1');
      expect(status({})).toBe('—');
    });
  });

  describe('Observabilidade', () => {
    it('agrupa status e latências por rota, mais movimentada primeiro', () => {
      const linhas = linhasPorRota(
        [
          { rota: 'lab-whoami', rotulo: '200', valor: 10 },
          { rota: 'lab-httpbin', rotulo: '404', valor: 3 },
          { rota: 'lab-whoami', rotulo: '502', valor: 1 },
        ],
        [
          { rota: 'lab-whoami', rotulo: 'request', valor: 2.5 },
          { rota: 'lab-whoami', rotulo: 'upstream', valor: 1.1 },
          { rota: 'lab-whoami', rotulo: 'apisix', valor: 1.4 },
        ],
      );
      expect(linhas).toEqual([
        {
          rota: 'lab-whoami',
          total: 11,
          porStatus: { '200': 10, '502': 1 },
          latenciaMediaMs: 2.5,
          latenciaUpstreamMs: 1.1,
        },
        {
          rota: 'lab-httpbin',
          total: 3,
          porStatus: { '404': 3 },
          latenciaMediaMs: null,
          latenciaUpstreamMs: null,
        },
      ]);
    });

    it('junta logs pelo request id, mais recentes primeiro', () => {
      const log = (momento: string, requestId: string | null): LogRecebido => ({
        momento,
        rota: 'lab-whoami',
        metodo: 'GET',
        uri: '/whoami/',
        status: 200,
        latenciaMs: 2,
        latenciaUpstreamMs: 1,
        requestId,
        consumer: null,
        upstream: '172.18.0.5:80',
        clienteIp: '172.18.0.9',
      });
      const a = log('2026-12-13T10:00:00Z', 'a');
      const b = log('2026-12-13T10:00:02Z', 'b');
      const semId = log('2026-12-13T10:00:01Z', null);
      expect(juntarLogs([b, a], [a, semId])).toEqual([b, semId, a]);
    });
  });

  describe('Console', () => {
    it('confere o JSON só para a Admin API', () => {
      expect(
        corpoInvalido({
          destino: 'ADMIN',
          metodo: 'PUT',
          caminho: '/apisix/admin/routes/teste-x',
          corpo: '{"uri":',
        }),
      ).toMatch(/não é um JSON válido/);
      expect(
        corpoInvalido({
          destino: 'ADMIN',
          metodo: 'PUT',
          caminho: '/apisix/admin/routes/teste-x',
          corpo: '{"uri":"/x"}',
        }),
      ).toBeNull();
      expect(
        corpoInvalido({
          destino: 'GATEWAY',
          metodo: 'POST',
          caminho: '/httpbin/post',
          corpo: 'texto livre',
        }),
      ).toBeNull();
      expect(
        corpoInvalido({ destino: 'ADMIN', metodo: 'GET', caminho: '/apisix/admin/routes' }),
      ).toBeNull();
    });
  });
});
