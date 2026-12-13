import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EventosReceptor } from '../../../core/api/eventos-receptor';
import { GatewayApi } from '../../../core/api/gateway-api';
import { LogRecebido, Logger, Metricas, Serie } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe } from '../../../core/util/eventos-dom';
import { faixaStatus, formatarData } from '../../../core/util/formatos';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { MetricasApi } from '../metricas-api';

/** Um pouco mais que o refresh_interval do exportador Prometheus (apisix/config.yaml). */
export const ESPERA_REFRESH_MS = 2500;

export interface LinhaRota {
  rota: string;
  total: number;
  porStatus: Record<string, number>;
  latenciaMediaMs: number | null;
  latenciaUpstreamMs: number | null;
}

/**
 * Junta as séries do Prometheus por rota: requisições por status (apisix_http_status) e latência média
 * (tipos "request" e "upstream" da série de latência, já calculada pelo backend como sum/count).
 */
export function linhasPorRota(status: readonly Serie[], latencia: readonly Serie[]): LinhaRota[] {
  const mapa = new Map<string, LinhaRota>();
  const linha = (rota: string) => {
    let l = mapa.get(rota);
    if (!l) {
      l = { rota, total: 0, porStatus: {}, latenciaMediaMs: null, latenciaUpstreamMs: null };
      mapa.set(rota, l);
    }
    return l;
  };
  for (const s of status) {
    const l = linha(s.rota);
    l.porStatus[s.rotulo] = (l.porStatus[s.rotulo] ?? 0) + s.valor;
    l.total += s.valor;
  }
  for (const s of latencia) {
    if (s.rotulo === 'request') linha(s.rota).latenciaMediaMs = s.valor;
    if (s.rotulo === 'upstream') linha(s.rota).latenciaUpstreamMs = s.valor;
  }
  return [...mapa.values()].sort((a, b) => b.total - a.total || a.rota.localeCompare(b.rota));
}

/** Junta os logs do SSE com os lidos do backend, sem repetir pelo request id, mais recentes primeiro. */
export function juntarLogs(
  aoVivo: readonly LogRecebido[],
  lidos: readonly LogRecebido[],
): LogRecebido[] {
  const vistos = new Set<string>();
  const todos: LogRecebido[] = [];
  for (const l of [...aoVivo, ...lidos]) {
    const chave = l.requestId ?? `${l.momento}|${l.uri}`;
    if (vistos.has(chave)) continue;
    vistos.add(chave);
    todos.push(l);
  }
  return todos.sort((a, b) => b.momento.localeCompare(a.momento));
}

@Component({
  selector: 'app-metricas-page',
  imports: [PaginaCabecalho, TabelaEndpoints],
  templateUrl: './metricas-page.html',
  styles: '.texto-metricas { max-height: 24rem; overflow: auto; }',
  host: { class: 'pagina', 'data-tipo': 'metrica' },
})
export class MetricasPage {
  private readonly api = inject(MetricasApi);
  private readonly gateway = inject(GatewayApi);
  private readonly eventos = inject(EventosReceptor);

  protected readonly metricas = signal<Metricas | null>(null);
  protected readonly logger = signal<Logger>({ ativo: false, lote: 5, esperaSegundos: 3 });
  protected readonly lidos = signal<LogRecebido[]>([]);
  protected readonly mostrarTexto = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly aguardando = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly conectado = this.eventos.conectado;

  protected readonly linhas = computed(() =>
    linhasPorRota(this.metricas()?.status ?? [], this.metricas()?.latencia ?? []),
  );
  protected readonly statusVistos = computed(() =>
    [...new Set(this.linhas().flatMap((l) => Object.keys(l.porStatus)))].sort(),
  );
  protected readonly logs = computed(() =>
    juntarLogs(this.eventos.logs(), this.lidos()).slice(0, 50),
  );

  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;
  protected readonly faixaStatus = faixaStatus;
  protected readonly formatarData = formatarData;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'GET /apisix/prometheus/metrics',
      cli: 'curl -s http://localhost:29091/apisix/prometheus/metrics | grep apisix_http_status',
      descricao:
        'Formato de exposição do Prometheus: contadores e histogramas com rótulos (route, code, node…).',
    },
    {
      endpoint: 'http-logger (global rule lab-logs)',
      cli: '{"http-logger":{"uri":"http://backend:28480/v1/receptor/logs","batch_max_size":5,"inactive_timeout":3,"concat_method":"json"}}',
      descricao: 'Cada requisição vira um JSON; o APISIX junta em lotes e manda por POST.',
    },
    {
      endpoint: 'GET /v1/receptor/eventos (backend)',
      cli: 'curl -sN http://localhost:28480/v1/receptor/eventos',
      descricao: 'O backend repassa cada log recebido por SSE para esta tela.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.metricas().subscribe({
      next: (r) => this.metricas.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
    this.api.logger().subscribe({ next: (r) => this.logger.set(r.dados), error: () => undefined });
    this.api
      .recebidos()
      .subscribe({ next: (r) => this.lidos.set(r.dados.logs), error: () => undefined });
  }

  protected campoLogger<K extends keyof Logger>(chave: K, valor: Logger[K]): void {
    this.logger.update((l) => ({ ...l, [chave]: valor }));
  }

  protected aplicarLogger(ativo: boolean): Promise<void> {
    return this.executar(async () => {
      const l = this.logger();
      const r = await firstValueFrom(
        this.api.configurarLogger({ ativo, lote: l.lote, esperaSegundos: l.esperaSegundos }),
      );
      this.logger.set(r.dados);
      this.aviso.set(
        ativo
          ? `http-logger ligado: lotes de ${r.dados.lote} ou a cada ${r.dados.esperaSegundos} s sem tráfego.`
          : 'http-logger desligado.',
      );
    });
  }

  /** Gera tráfego variado (200, 404 e, se a rota de auth exigir credencial, 401) para as métricas mudarem. */
  protected gerarTrafego(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(
        this.gateway.rajada({ metodo: 'GET', caminho: '/whoami/', quantidade: 10 }),
      );
      await firstValueFrom(
        this.gateway.rajada({ metodo: 'GET', caminho: '/httpbin/status/404', quantidade: 3 }),
      );
      await firstValueFrom(
        this.gateway.rajada({ metodo: 'GET', caminho: '/auth/headers', quantidade: 2 }),
      );
      // O APISIX agrega as métricas a cada refresh_interval (2 s no lab): lidas na hora, viriam sem este tráfego
      this.aguardando.set(true);
      await new Promise((pronto) => setTimeout(pronto, ESPERA_REFRESH_MS));
      this.aguardando.set(false);
      const r = await firstValueFrom(this.api.metricas());
      this.metricas.set(r.dados);
      this.aviso.set(
        '15 requisições: 10 em /whoami/, 3 em /httpbin/status/404 e 2 em /auth/headers.',
      );
    });
  }

  protected limparLogs(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.limparRecebidos());
      this.lidos.set([]);
      this.eventos.limpar();
    });
  }

  private async executar(acao: () => Promise<void>): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.aviso.set(null);
    try {
      await acao();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
