import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import { EstadoPlugins, Json, PedidoPluginsRota, RespostaGateway } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { PluginsApi } from '../plugins-api';

export interface FormPlugins {
  upstreamAtivo: boolean;
  upstreamNome: string;
  upstreamValor: string;
  respostaAtivo: boolean;
  respostaNome: string;
  respostaValor: string;
  cors: boolean;
  usarPluginConfig: boolean;
}

export function pedidoPlugins(f: FormPlugins): PedidoPluginsRota {
  return {
    cabecalhoUpstream: f.upstreamAtivo
      ? { nome: f.upstreamNome.trim(), valor: f.upstreamValor }
      : null,
    cabecalhoResposta: f.respostaAtivo
      ? { nome: f.respostaNome.trim(), valor: f.respostaValor }
      : null,
    cors: f.cors,
    usarPluginConfig: f.usarPluginConfig,
  };
}

/** Fases do ciclo de uma requisição no APISIX, com exemplos de plugins e a prioridade de cada um. */
export const FASES: readonly { fase: string; plugins: string }[] = [
  {
    fase: 'rewrite',
    plugins: 'proxy-rewrite (1008), key-auth (2500), jwt-auth (2510), openid-connect (2599)',
  },
  {
    fase: 'access',
    plugins:
      'limit-req (1001), limit-count (1002), limit-conn (1003), opa (2001), api-breaker (1005)',
  },
  { fase: 'header_filter / body_filter', plugins: 'response-rewrite (899), cors (4000)' },
  { fase: 'log', plugins: 'http-logger (410), prometheus (500)' },
];

@Component({
  selector: 'app-plugins-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson, RespostaGatewayView],
  templateUrl: './plugins-page.html',
  host: { class: 'pagina', 'data-tipo': 'plugin' },
})
export class PluginsPage {
  private readonly api = inject(PluginsApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly fases = FASES;
  protected readonly estado = signal<EstadoPlugins | null>(null);
  protected readonly form = signal<FormPlugins>({
    upstreamAtivo: true,
    upstreamNome: 'X-Loja',
    upstreamValor: 'lab',
    respostaAtivo: true,
    respostaNome: 'X-Gateway',
    respostaValor: 'rota',
    cors: false,
    usarPluginConfig: false,
  });
  protected readonly valorGlobal = signal('global');
  protected readonly resposta = signal<RespostaGateway | null>(null);
  protected readonly nomeSchema = signal('limit-count');
  protected readonly schema = signal<Json | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly valorDe = valorDe;
  protected readonly marcadoDe = marcadoDe;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'PUT /apisix/admin/routes/lab-plugins',
      cli: 'curl -s -X PUT -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes/lab-plugins -d @rota.json',
      descricao: 'A rota inteira com o bloco plugins: proxy-rewrite, response-rewrite, cors.',
    },
    {
      endpoint: 'PUT /apisix/admin/plugin_configs/lab-padrao',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/plugin_configs/lab-padrao',
      descricao: 'Um conjunto de plugins reaproveitável: a rota aponta plugin_config_id.',
    },
    {
      endpoint: 'PUT /apisix/admin/global_rules/lab-plugins-global',
      cli: 'curl -s -X PUT -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/global_rules/lab-plugins-global -d \'{"plugins":{"response-rewrite":{"headers":{"set":{"X-Gateway":"global"}}}}}\'',
      descricao: 'Plugins que valem para todas as rotas.',
    },
    {
      endpoint: 'GET /apisix/admin/plugins/{nome}',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/plugins/limit-count | jq',
      descricao: 'JSON Schema do plugin na versão em execução: a fonte de verdade dos campos.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => this.estado.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof FormPlugins>(chave: K, valor: FormPlugins[K]): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.rota(pedidoPlugins(this.form())));
      this.estado.set(r.dados);
      this.aviso.set('Rota lab-plugins regravada. Teste /plugins/headers e compare.');
    });
  }

  protected global(ativo: boolean): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.global({ ativo, valor: this.valorGlobal() }));
      this.estado.set(r.dados);
      this.aviso.set(
        ativo
          ? 'Global rule ligada: X-Gateway em todas as rotas. Onde a rota também define X-Gateway, a rota vence.'
          : 'Global rule apagada.',
      );
    });
  }

  protected testar(caminho: string): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(
        this.gateway.requisicao({
          metodo: 'GET',
          caminho,
          cabecalhos: { Origin: 'http://outra-origem.lab' },
        }),
      );
      this.resposta.set(r.dados);
    });
  }

  protected verSchema(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.schema(this.nomeSchema().trim()));
      this.schema.set(r.dados);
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
