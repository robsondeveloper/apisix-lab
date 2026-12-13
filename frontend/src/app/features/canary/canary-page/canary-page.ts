import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EventosReceptor } from '../../../core/api/eventos-receptor';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  EspelhoRecebido,
  EstadoCanary,
  ModoCanary,
  PedidoCanary,
  Rajada,
} from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe, valorDe } from '../../../core/util/eventos-dom';
import { formatarData } from '../../../core/util/formatos';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RajadaResumo } from '../../../shared/ui/rajada-resumo/rajada-resumo';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { CanaryApi } from '../canary-api';

/** Junta as cópias do SSE com as lidas do backend, sem repetir (mesmo momento + caminho), mais recentes primeiro. */
export function juntarEspelhos(
  aoVivo: readonly EspelhoRecebido[],
  lidos: readonly EspelhoRecebido[],
): EspelhoRecebido[] {
  const vistos = new Set<string>();
  const todos: EspelhoRecebido[] = [];
  for (const e of [...aoVivo, ...lidos]) {
    const chave = `${e.momento}|${e.metodo}|${e.caminho}|${e.cabecalhos['x-request-id'] ?? ''}`;
    if (vistos.has(chave)) continue;
    vistos.add(chave);
    todos.push(e);
  }
  return todos.sort((a, b) => b.momento.localeCompare(a.momento));
}

@Component({
  selector: 'app-canary-page',
  imports: [PaginaCabecalho, TabelaEndpoints, RajadaResumo, VisorJson],
  templateUrl: './canary-page.html',
  host: { class: 'pagina', 'data-tipo': 'trafego' },
})
export class CanaryPage {
  private readonly api = inject(CanaryApi);
  private readonly gateway = inject(GatewayApi);
  private readonly eventos = inject(EventosReceptor);

  protected readonly estado = signal<EstadoCanary | null>(null);
  protected readonly form = signal<PedidoCanary>({
    modo: 'peso',
    pesoV2: 10,
    upstreamAtivo: 'v1',
    espelho: false,
  });
  protected readonly comCabecalho = signal(false);
  protected readonly quantidade = signal(50);
  protected readonly rajada = signal<Rajada | null>(null);
  protected readonly lidos = signal<EspelhoRecebido[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);
  protected readonly conectado = this.eventos.conectado;

  protected readonly espelhos = computed(() =>
    juntarEspelhos(this.eventos.espelhos(), this.lidos()).slice(0, 30),
  );

  protected readonly valorDe = valorDe;
  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;
  protected readonly formatarData = formatarData;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'traffic-split (weighted_upstreams)',
      cli: '{"traffic-split":{"rules":[{"weighted_upstreams":[{"upstream_id":"lab-whoami-v2","weight":10},{"weight":90}]}]}}',
      descricao: 'Sem upstream_id, a fatia vai ao upstream da própria rota (v1).',
    },
    {
      endpoint: 'traffic-split (match.vars)',
      cli: '{"match":[{"vars":[["http_x_canary","==","sim"]]}]}',
      descricao: 'Variáveis do NGINX: o cabeçalho X-Canary vira http_x_canary.',
    },
    {
      endpoint: 'proxy-mirror',
      cli: 'curl -sN http://localhost:28480/v1/receptor/eventos',
      descricao:
        'Cópia de cada requisição para http://backend:28480/v1/receptor/espelho; a resposta da cópia é descartada.',
    },
    {
      endpoint: 'PUT /apisix/admin/routes/lab-canary',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes/lab-canary | jq .value.plugins',
      descricao:
        'Blue-green: o upstream_id da rota troca de lab-whoami-v1 para lab-whoami-v2 de uma vez.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        this.form.set({
          modo: r.dados.modo,
          pesoV2: r.dados.pesoV2,
          upstreamAtivo: r.dados.upstreamAtivo,
          espelho: r.dados.espelho,
        });
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
    this.api
      .recebidos()
      .subscribe({ next: (r) => this.lidos.set(r.dados.espelhos), error: () => undefined });
  }

  protected campo<K extends keyof PedidoCanary>(chave: K, valor: PedidoCanary[K]): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected modoDe(evento: Event): ModoCanary {
    return valorDe(evento) as ModoCanary;
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.configurar(this.form()));
      this.estado.set(r.dados);
      const f = this.form();
      this.aviso.set(
        f.modo === 'peso'
          ? `${100 - f.pesoV2}% v1 e ${f.pesoV2}% v2.`
          : f.modo === 'cabecalho'
            ? 'Só quem manda X-Canary: sim vai à v2.'
            : `Tudo na ${f.upstreamAtivo}.`,
      );
    });
  }

  protected disparar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(
        this.gateway.rajada({
          metodo: 'GET',
          caminho: '/canary/',
          quantidade: this.quantidade(),
          cabecalhos: this.comCabecalho() ? { 'X-Canary': 'sim' } : {},
        }),
      );
      this.rajada.set(r.dados);
    });
  }

  protected limpar(): Promise<void> {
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
