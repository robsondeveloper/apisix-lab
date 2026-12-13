import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  ChaveValkey,
  EstadoLimites,
  PedidoLimites,
  PluginLimite,
  Rajada,
} from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe, valorDe } from '../../../core/util/eventos-dom';
import { faixaStatus, formatarDuracao } from '../../../core/util/formatos';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RajadaResumo } from '../../../shared/ui/rajada-resumo/rajada-resumo';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { LimitesApi } from '../limites-api';

/** limit-req e limit-conn só aparecem com requisições simultâneas; limit-count, em sequência. */
export function concorrentesPara(plugin: PluginLimite): boolean {
  return plugin !== 'limit-count';
}

/** Caminho da rajada: com limit-conn, cada requisição segura a conexão (o whoami espera ?wait=). */
export function caminhoPara(plugin: PluginLimite): string {
  return plugin === 'limit-conn' ? '/limites/?wait=500ms' : '/limites/';
}

@Component({
  selector: 'app-limites-page',
  imports: [PaginaCabecalho, TabelaEndpoints, RajadaResumo, VisorJson],
  templateUrl: './limites-page.html',
  host: { class: 'pagina', 'data-tipo': 'limite' },
})
export class LimitesPage {
  private readonly api = inject(LimitesApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly estado = signal<EstadoLimites | null>(null);
  protected readonly form = signal<Required<PedidoLimites>>({
    plugin: 'limit-count',
    politica: 'local',
    quantidade: 5,
    janelaSegundos: 60,
    taxa: 1,
    burst: 2,
    conexoes: 2,
  });
  protected readonly quantidadeRajada = signal(10);
  protected readonly concorrentes = signal(false);
  protected readonly rajada = signal<Rajada | null>(null);
  protected readonly chaves = signal<ChaveValkey[] | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly valorDe = valorDe;
  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;
  protected readonly faixaStatus = faixaStatus;
  protected readonly formatarDuracao = formatarDuracao;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'limit-count',
      cli: '{"limit-count":{"count":5,"time_window":60,"key":"remote_addr","policy":"redis","redis_host":"valkey"}}',
      descricao: 'Janela fixa: N requisições por janela, por chave. Cabeçalhos X-RateLimit-*.',
    },
    {
      endpoint: 'limit-req',
      cli: '{"limit-req":{"rate":1,"burst":2,"key":"remote_addr","nodelay":false}}',
      descricao:
        'Leaky bucket: taxa constante; o excedente dentro do burst espera, o resto recebe 429.',
    },
    {
      endpoint: 'limit-conn',
      cli: '{"limit-conn":{"conn":2,"burst":0,"default_conn_delay":0.1,"key":"remote_addr"}}',
      descricao: 'Conexões simultâneas por chave.',
    },
    {
      endpoint: 'SCAN · GET · TTL (Valkey)',
      cli: "docker exec -it apisix-lab-valkey valkey-cli --scan --pattern 'plugin-limit-*'",
      descricao: 'O contador do limit-count com policy redis: uma string com TTL igual à janela.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        const c = (r.dados.configuracao ?? {}) as Record<string, unknown>;
        if (r.dados.plugin) {
          this.form.update((f) => ({
            ...f,
            plugin: r.dados.plugin!,
            politica: c['policy'] === 'redis' ? 'redis' : 'local',
            quantidade: Number(c['count'] ?? f.quantidade),
            janelaSegundos: Number(c['time_window'] ?? f.janelaSegundos),
            taxa: Number(c['rate'] ?? f.taxa),
            burst: Number(c['burst'] ?? f.burst),
            conexoes: Number(c['conn'] ?? f.conexoes),
          }));
          this.concorrentes.set(concorrentesPara(r.dados.plugin));
        }
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof PedidoLimites>(
    chave: K,
    valor: Required<PedidoLimites>[K],
  ): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
    if (chave === 'plugin') this.concorrentes.set(concorrentesPara(valor as PluginLimite));
  }

  protected pluginDe(evento: Event): PluginLimite {
    return valorDe(evento) as PluginLimite;
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.configurar(this.form()));
      this.estado.set(r.dados);
      this.rajada.set(null);
      this.aviso.set(`Rota lab-limites com ${r.dados.plugin}. Dispare a rajada.`);
    });
  }

  protected disparar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(
        this.gateway.rajada({
          metodo: 'GET',
          caminho: caminhoPara(this.form().plugin),
          quantidade: this.quantidadeRajada(),
          concorrentes: this.concorrentes(),
        }),
      );
      this.rajada.set(r.dados);
      if (this.form().plugin === 'limit-count' && this.form().politica === 'redis') {
        const chaves = await firstValueFrom(this.api.valkey());
        this.chaves.set(chaves.dados);
      }
    });
  }

  protected lerValkey(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.valkey());
      this.chaves.set(r.dados);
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
