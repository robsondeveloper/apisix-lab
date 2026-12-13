import { Component, inject, signal } from '@angular/core';
import { DestinoConsole, PedidoConsole, RespostaConsole } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { valorDe } from '../../../core/util/eventos-dom';
import { faixaStatus, formatarDuracao } from '../../../core/util/formatos';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { corpoLegivel } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { ConsoleApi } from '../console-api';

interface Exemplo {
  rotulo: string;
  pedido: PedidoConsole;
}

export const EXEMPLOS: readonly Exemplo[] = [
  { rotulo: 'Rotas', pedido: { destino: 'ADMIN', metodo: 'GET', caminho: '/apisix/admin/routes' } },
  {
    rotulo: 'Upstream lab-whoami',
    pedido: { destino: 'ADMIN', metodo: 'GET', caminho: '/apisix/admin/upstreams/lab-whoami' },
  },
  {
    rotulo: 'Consumers (credenciais mascaradas)',
    pedido: { destino: 'ADMIN', metodo: 'GET', caminho: '/apisix/admin/consumers' },
  },
  {
    rotulo: 'Schema do limit-count',
    pedido: { destino: 'ADMIN', metodo: 'GET', caminho: '/apisix/admin/plugins/limit-count' },
  },
  {
    rotulo: 'Criar a rota teste-eco',
    pedido: {
      destino: 'ADMIN',
      metodo: 'PUT',
      caminho: '/apisix/admin/routes/teste-eco',
      corpo:
        '{\n  "uri": "/eco/*",\n  "upstream_id": "lab-httpbin",\n  "plugins": {\n    "proxy-rewrite": { "regex_uri": ["^/eco/(.*)", "/$1"] }\n  }\n}',
    },
  },
  {
    rotulo: 'Usar a teste-eco',
    pedido: { destino: 'GATEWAY', metodo: 'GET', caminho: '/eco/get' },
  },
  {
    rotulo: 'Apagar a teste-eco',
    pedido: { destino: 'ADMIN', metodo: 'DELETE', caminho: '/apisix/admin/routes/teste-eco' },
  },
  {
    rotulo: 'Gravar fora do lab (recusado)',
    pedido: {
      destino: 'ADMIN',
      metodo: 'PUT',
      caminho: '/apisix/admin/routes/producao',
      corpo: '{"uri": "/x"}',
    },
  },
];

/** Conferência no navegador antes de enviar: na Admin API, o corpo (se houver) precisa ser JSON. */
export function corpoInvalido(pedido: PedidoConsole): string | null {
  const corpo = pedido.corpo?.trim();
  if (!corpo || pedido.destino !== 'ADMIN') return null;
  try {
    JSON.parse(corpo);
    return null;
  } catch (e) {
    return `O corpo não é um JSON válido: ${(e as Error).message}`;
  }
}

@Component({
  selector: 'app-console-page',
  imports: [PaginaCabecalho, TabelaEndpoints],
  templateUrl: './console-page.html',
  host: { class: 'pagina', 'data-tipo': 'api' },
})
export class ConsolePage {
  private readonly api = inject(ConsoleApi);

  protected readonly destino = signal<DestinoConsole>('ADMIN');
  protected readonly metodo = signal('GET');
  protected readonly caminho = signal('/apisix/admin/routes');
  protected readonly corpo = signal('');
  protected readonly resposta = signal<RespostaConsole | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);

  protected readonly exemplos = EXEMPLOS;
  protected readonly metodos = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'];
  protected readonly faixaStatus = faixaStatus;
  protected readonly formatarDuracao = formatarDuracao;
  protected readonly corpoLegivel = corpoLegivel;
  protected readonly valorDe = valorDe;
  protected readonly entradas = (o: Record<string, string>) => Object.entries(o);

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'Admin API · http://localhost:39180',
      cli: 'curl -s -H "X-API-KEY: $APISIX_ADMIN_KEY" http://localhost:39180/apisix/admin/routes',
      descricao:
        'O console injeta a admin key. Escrita só em objetos lab-* e teste-* dos tipos comuns.',
    },
    {
      endpoint: 'Gateway · http://localhost:39080',
      cli: 'curl -si http://localhost:39080/whoami/',
      descricao: 'Qualquer caminho; o 404 de rota inexistente vem do próprio APISIX.',
    },
    {
      endpoint: 'adc (APISIX Declarative CLI)',
      cli: 'adc dump --backend apisix --server http://localhost:39180 --token $APISIX_ADMIN_KEY',
      descricao: 'Fora do lab: exporta e sincroniza a configuração em YAML (GitOps).',
    },
  ];

  protected usar(e: Exemplo): void {
    this.destino.set(e.pedido.destino);
    this.metodo.set(e.pedido.metodo);
    this.caminho.set(e.pedido.caminho);
    this.corpo.set(e.pedido.corpo ?? '');
  }

  protected trocarDestino(destino: DestinoConsole): void {
    this.destino.set(destino);
    this.caminho.set(destino === 'ADMIN' ? '/apisix/admin/routes' : '/whoami/');
    this.metodo.set('GET');
    this.corpo.set('');
  }

  protected enviar(): void {
    const pedido: PedidoConsole = {
      destino: this.destino(),
      metodo: this.metodo(),
      caminho: this.caminho().trim(),
      corpo: this.metodo() === 'GET' || this.metodo() === 'DELETE' ? null : this.corpo() || null,
    };
    const invalido = corpoInvalido(pedido);
    if (invalido) {
      this.erro.set(invalido);
      return;
    }
    this.ocupado.set(true);
    this.erro.set(null);
    this.api.executar(pedido).subscribe({
      next: (r) => {
        this.resposta.set(r.dados);
        this.ocupado.set(false);
      },
      error: (e) => {
        this.resposta.set(null);
        this.erro.set(mensagemDeErro(e));
        this.ocupado.set(false);
      },
    });
  }
}
