import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import { PedidoRota, Recursos, RespostaGateway, RotaGravada } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { RotasApi } from '../rotas-api';

export const METODOS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'] as const;

export interface FormRota {
  uri: string;
  metodos: readonly string[];
  host: string;
  destino: 'upstream' | 'servico';
  upstreamId: string;
  servicoId: string;
}

/** O formulário vira o corpo do PUT: só um entre upstream e serviço, host só quando preenchido. */
export function pedidoRota(form: FormRota): PedidoRota {
  return {
    uri: form.uri.trim(),
    metodos: [...form.metodos],
    host: form.host.trim() || null,
    upstreamId: form.destino === 'upstream' ? form.upstreamId : null,
    servicoId: form.destino === 'servico' ? form.servicoId : null,
  };
}

/** Nós de um upstream em uma linha: "whoami-v1:80 (peso 1), whoami-v2:80 (peso 1)". */
export function nos(mapa: Record<string, number>): string {
  return Object.entries(mapa)
    .map(([no, peso]) => `${no} (peso ${peso})`)
    .join(', ');
}

/** Um caminho de teste que casa com a uri ("/produtos/*" → "/produtos/1"). */
export function caminhoDeTeste(uri: string): string {
  return uri.endsWith('*') ? uri.slice(0, -1) + '1' : uri;
}

@Component({
  selector: 'app-rotas-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson, RespostaGatewayView],
  templateUrl: './rotas-page.html',
  host: { class: 'pagina', 'data-tipo': 'rota' },
})
export class RotasPage {
  private readonly api = inject(RotasApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly metodos = METODOS;
  protected readonly recursos = signal<Recursos | null>(null);
  protected readonly id = signal('lab-produtos');
  protected readonly form = signal<FormRota>({
    uri: '/produtos/*',
    metodos: ['GET'],
    host: '',
    destino: 'upstream',
    upstreamId: 'lab-httpbin',
    servicoId: 'lab-loja',
  });
  protected readonly gravada = signal<RotaGravada | null>(null);
  protected readonly caminhoTeste = signal('/produtos/1');
  protected readonly metodoTeste = signal('GET');
  protected readonly resposta = signal<RespostaGateway | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly servicoCriado = computed(
    () => this.recursos()?.servicos.some((s) => s.id === 'lab-loja') ?? false,
  );

  protected readonly valorDe = valorDe;
  protected readonly nos = nos;
  protected readonly marcadoDe = marcadoDe;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'PUT /apisix/admin/routes/{id}',
      cli: 'curl -s -X PUT -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes/lab-produtos -d \'{"uri":"/produtos/*","upstream_id":"lab-httpbin"}\'',
      descricao:
        'Cria ou troca a rota inteira (PATCH muda só os campos enviados). Vale no gateway em milissegundos.',
    },
    {
      endpoint: 'PUT /apisix/admin/services/{id}',
      cli: 'curl -s -X PUT -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/services/lab-loja -d \'{"upstream_id":"lab-httpbin"}\'',
      descricao: 'Serviço: upstream + plugins que várias rotas herdam (service_id na rota).',
    },
    {
      endpoint: 'GET /apisix/admin/upstreams',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/upstreams',
      descricao: 'Os upstreams do lab: whoami (v1 e v2), httpbin e o da resiliência.',
    },
    {
      endpoint: 'range /apisix/routes/{id}',
      cli: 'docker exec -it apisix-lab-etcd etcdctl get /apisix/routes/lab-produtos -w json',
      descricao: 'A mesma rota no etcd, com create_revision, mod_revision e version.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.listar().subscribe({
      next: (r) => this.recursos.set(r.dados),
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof FormRota>(chave: K, valor: FormRota[K]): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected alternarMetodo(metodo: string, marcado: boolean): void {
    this.form.update((f) => ({
      ...f,
      metodos: marcado ? [...f.metodos, metodo] : f.metodos.filter((m) => m !== metodo),
    }));
  }

  protected gravar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.gravar(this.id().trim(), pedidoRota(this.form())));
      this.gravada.set(r.dados);
      this.caminhoTeste.set(caminhoDeTeste(this.form().uri.trim()));
      this.aviso.set(
        `Rota ${r.dados.id} gravada: revisão ${r.dados.etcd.modRevision} no etcd. Teste agora, sem reload.`,
      );
      this.carregar();
    });
  }

  protected apagar(id: string): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(this.api.apagar(id));
      this.aviso.set(`Rota ${id} apagada: a próxima requisição recebe 404 do APISIX.`);
      if (this.gravada()?.id === id) this.gravada.set(null);
      this.carregar();
    });
  }

  /** Serviço lab-loja: upstream httpbin + proxy-rewrite que tira o prefixo /loja. */
  protected criarServico(): Promise<void> {
    return this.executar(async () => {
      await firstValueFrom(
        this.api.gravarServico('lab-loja', { upstreamId: 'lab-httpbin', prefixoRemovido: '/loja' }),
      );
      this.form.update((f) => ({
        ...f,
        uri: '/loja/*',
        destino: 'servico',
        servicoId: 'lab-loja',
      }));
      this.id.set('lab-loja');
      this.aviso.set(
        'Serviço lab-loja criado. Grave a rota lab-loja (/loja/*) apontando para ele e teste /loja/get.',
      );
      this.carregar();
    });
  }

  protected testar(caminho = this.caminhoTeste(), metodo = this.metodoTeste()): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.gateway.requisicao({ metodo, caminho }));
      this.resposta.set(r.dados);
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
