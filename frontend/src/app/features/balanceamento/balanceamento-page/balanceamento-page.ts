import { Component, DestroyRef, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  Balanceamento,
  ChaveHash,
  PedidoBalanceamento,
  Rajada,
  TipoBalanceamento,
} from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe, valorDe } from '../../../core/util/eventos-dom';
import { BotaoCopiar } from '../../../shared/ui/botao-copiar/botao-copiar';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RajadaResumo } from '../../../shared/ui/rajada-resumo/rajada-resumo';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { BalanceamentoApi } from '../balanceamento-api';

export const TIPOS: readonly { valor: TipoBalanceamento; rotulo: string }[] = [
  { valor: 'roundrobin', rotulo: 'roundrobin (rodízio ponderado)' },
  { valor: 'chash', rotulo: 'chash (hash consistente)' },
  { valor: 'least_conn', rotulo: 'least_conn (menos conexões)' },
  { valor: 'ewma', rotulo: 'ewma (menor latência média)' },
];

/** O estado atual do upstream vira o formulário (pesos pelo nome do nó). */
export function formDoEstado(estado: Balanceamento): PedidoBalanceamento {
  return {
    tipo: estado.tipo,
    pesoV1: estado.pesos['whoami-v1:80'] ?? 1,
    pesoV2: estado.pesos['whoami-v2:80'] ?? 1,
    chave: estado.chave ?? 'remote_addr',
    healthCheckAtivo: estado.healthCheckAtivo,
    healthCheckPassivo: estado.healthCheckPassivo,
  };
}

@Component({
  selector: 'app-balanceamento-page',
  imports: [PaginaCabecalho, TabelaEndpoints, RajadaResumo, BotaoCopiar],
  templateUrl: './balanceamento-page.html',
  host: { class: 'pagina', 'data-tipo': 'upstream' },
})
export class BalanceamentoPage {
  private readonly api = inject(BalanceamentoApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly tipos = TIPOS;
  protected readonly estado = signal<Balanceamento | null>(null);
  protected readonly form = signal<PedidoBalanceamento>({
    tipo: 'roundrobin',
    pesoV1: 1,
    pesoV2: 1,
    chave: 'remote_addr',
    healthCheckAtivo: false,
    healthCheckPassivo: false,
  });
  protected readonly cliente = signal('ana');
  protected readonly rajada = signal<Rajada | null>(null);
  protected readonly acompanhando = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly valorDe = valorDe;
  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;
  protected readonly comandoParar = 'docker compose pause whoami-v2';
  protected readonly comandoIniciar = 'docker compose unpause whoami-v2';

  private timer: ReturnType<typeof setInterval> | null = null;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'PATCH /apisix/admin/upstreams/lab-whoami',
      cli: 'curl -s -X PATCH -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/upstreams/lab-whoami -d \'{"nodes":{"whoami-v1:80":3,"whoami-v2:80":1}}\'',
      descricao:
        'Muda só os campos enviados: tipo, nós e pesos, chave do hash, checks (null remove).',
    },
    {
      endpoint: 'GET /v1/healthcheck/upstreams/lab-whoami (Control API)',
      cli: 'docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://apisix:9090/v1/healthcheck/upstreams/lab-whoami',
      descricao:
        'Estado de cada nó segundo o checker (healthy, unhealthy, mostly_*) e os contadores.',
    },
    {
      endpoint: 'GET /whoami/ × 20 (gateway)',
      cli: 'for i in $(seq 20); do curl -s http://localhost:39080/whoami/ | grep Name; done | sort | uniq -c',
      descricao: 'A distribuição real: o whoami responde com o próprio nome (--name v1 / v2).',
    },
  ];

  constructor() {
    this.carregar();
    inject(DestroyRef).onDestroy(() => this.pararAcompanhamento());
  }

  protected carregar(atualizarForm = true): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        if (atualizarForm) this.form.set(formDoEstado(r.dados));
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof PedidoBalanceamento>(
    chave: K,
    valor: PedidoBalanceamento[K],
  ): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.configurar(this.form()));
      this.estado.set(r.dados);
      this.aviso.set(
        `Upstream lab-whoami: ${r.dados.tipo}, pesos v1 ${this.form().pesoV1} e v2 ${this.form().pesoV2}.`,
      );
    });
  }

  protected disparar(): Promise<void> {
    return this.executar(async () => {
      const chash = this.form().tipo === 'chash' && this.form().chave === 'http_x_cliente';
      const r = await firstValueFrom(
        this.gateway.rajada({
          metodo: 'GET',
          caminho: '/whoami/',
          quantidade: 20,
          cabecalhos: chash ? { 'X-Cliente': this.cliente() } : {},
        }),
      );
      this.rajada.set(r.dados);
      this.carregar(false);
    });
  }

  /** Roteiro 3: atualiza o estado dos nós a cada 2 s enquanto o aluno congela e solta o whoami-v2. */
  protected alternarAcompanhamento(): void {
    if (this.timer) {
      this.pararAcompanhamento();
      return;
    }
    this.acompanhando.set(true);
    this.timer = setInterval(() => this.carregar(false), 2000);
  }

  private pararAcompanhamento(): void {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
    this.acompanhando.set(false);
  }

  protected chaveDe(evento: Event): ChaveHash {
    return valorDe(evento) as ChaveHash;
  }

  protected tipoDe(evento: Event): TipoBalanceamento {
    return valorDe(evento) as TipoBalanceamento;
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
