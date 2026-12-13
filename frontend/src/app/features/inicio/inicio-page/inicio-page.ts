import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  Credenciais,
  Preparacao,
  RespostaGateway,
  SituacaoPasso,
  Status,
} from '../../../core/api/modelos';
import { ServidorStatus } from '../../../core/api/servidor-status';
import { MODULOS } from '../../../core/modulos';
import { mensagemDeErro } from '../../../core/util/erros';
import { BotaoCopiar } from '../../../shared/ui/botao-copiar/botao-copiar';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { TipoTag } from '../../../shared/ui/tipo-tag/tipo-tag';
import { SistemaApi } from '../sistema-api';

const ROTULO_SITUACAO: Record<SituacaoPasso, string> = {
  CRIADO: 'criado',
  JA_EXISTIA: 'já existia',
  ATUALIZADO: 'atualizado',
};

/** Chaves do etcd por tipo, na ordem em que fazem sentido para o aluno. */
export function chavesPorTipo(porTipo: Record<string, number>): { tipo: string; total: number }[] {
  const ordem = ['routes', 'services', 'upstreams', 'consumers', 'plugin_configs', 'global_rules'];
  return Object.entries(porTipo)
    .map(([tipo, total]) => ({ tipo, total }))
    .sort((a, b) => {
      const ia = ordem.indexOf(a.tipo);
      const ib = ordem.indexOf(b.tipo);
      return (ia < 0 ? 99 : ia) - (ib < 0 ? 99 : ib) || a.tipo.localeCompare(b.tipo);
    });
}

@Component({
  selector: 'app-inicio-page',
  imports: [
    PaginaCabecalho,
    TabelaEndpoints,
    TipoTag,
    RouterLink,
    BotaoCopiar,
    RespostaGatewayView,
  ],
  templateUrl: './inicio-page.html',
  styleUrl: './inicio-page.scss',
  host: { class: 'pagina', 'data-tipo': 'sistema' },
})
export class InicioPage {
  private readonly api = inject(SistemaApi);
  private readonly gateway = inject(GatewayApi);
  private readonly servidor = inject(ServidorStatus);

  protected readonly modulos = MODULOS.filter((m) => m.rota !== '');
  protected readonly status = signal<Status | null>(null);
  protected readonly carregando = signal(false);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly preparacao = signal<{ titulo: string; dados: Preparacao } | null>(null);
  protected readonly confirmandoRecriar = signal(false);
  protected readonly credenciais = signal<Credenciais | null>(null);
  protected readonly resposta = signal<RespostaGateway | null>(null);

  protected readonly rotuloSituacao = ROTULO_SITUACAO;
  protected readonly chaves = computed(() => chavesPorTipo(this.status()?.etcd.porTipo ?? {}));

  protected readonly resumoPreparacao = computed(() => {
    const p = this.preparacao();
    if (!p) return null;
    const contar = (s: SituacaoPasso) => p.dados.passos.filter((x) => x.situacao === s).length;
    return {
      criados: contar('CRIADO'),
      atualizados: contar('ATUALIZADO'),
      existiam: contar('JA_EXISTIA'),
    };
  });

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'GET /apisix/admin/plugins/list',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/plugins/list',
      descricao: 'Plugins compilados nesta versão (a lista plugins: do config.yaml restringe).',
    },
    {
      endpoint: 'GET /apisix/admin/routes',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes | jq \'.list[].value.id\'',
      descricao:
        'Rotas, no formato v3: {total, list:[{key, value}]}. Vale para upstreams, consumers…',
    },
    {
      endpoint: 'GET /v1/healthcheck (Control API)',
      cli: 'docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://apisix:9090/v1/healthcheck',
      descricao: 'Estado dos nós com health check. A Control API só existe na rede interna.',
    },
    {
      endpoint: 'range /apisix/ (etcd)',
      cli: 'docker exec -it apisix-lab-etcd etcdctl get /apisix/ --prefix --keys-only',
      descricao: 'Onde tudo mora: uma chave por objeto. O APISIX observa (watch) esse prefixo.',
    },
  ];

  constructor() {
    this.carregar();
    this.api
      .credenciais()
      .subscribe({ next: (r) => this.credenciais.set(r.dados), error: () => undefined });
  }

  protected carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.api.status().subscribe({
      next: (r) => {
        this.status.set(r.dados);
        this.carregando.set(false);
      },
      error: (e) => {
        this.erro.set(mensagemDeErro(e));
        this.carregando.set(false);
      },
    });
  }

  /** Roteiro 2: a primeira requisição pelo gateway. */
  protected async whoami(): Promise<void> {
    this.erro.set(null);
    try {
      const r = await firstValueFrom(
        this.gateway.requisicao({ metodo: 'GET', caminho: '/whoami/' }),
      );
      this.resposta.set(r.dados);
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    }
  }

  protected async preparar(): Promise<void> {
    await this.executar('Preparar', () => firstValueFrom(this.api.preparar()));
  }

  protected async recriar(): Promise<void> {
    if (!this.confirmandoRecriar()) {
      this.confirmandoRecriar.set(true);
      return;
    }
    this.confirmandoRecriar.set(false);
    await this.executar('Recriar do zero', () => firstValueFrom(this.api.recriar()));
  }

  private async executar(
    titulo: string,
    acao: () => Promise<{ dados: Preparacao }>,
  ): Promise<void> {
    this.ocupado.set(true);
    this.erro.set(null);
    this.preparacao.set(null);
    try {
      const r = await acao();
      this.preparacao.set({ titulo, dados: r.dados });
      this.carregar();
      this.servidor.verificar();
    } catch (e) {
      this.erro.set(mensagemDeErro(e));
    } finally {
      this.ocupado.set(false);
    }
  }
}
