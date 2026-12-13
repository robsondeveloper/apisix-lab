import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { EstadoOpa, PedidoTesteOpa, TesteOpa } from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { valorDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { OpaApi } from '../opa-api';

export const PERSONAS_OPA = [
  { usuario: 'ana', papel: 'gerente' },
  { usuario: 'bruno', papel: 'vendedor' },
  { usuario: 'carla', papel: 'cliente' },
] as const;

export const METODOS_OPA = ['GET', 'POST', 'PUT', 'DELETE'] as const;

/** Linha da matriz pessoa × método, para as 12 combinações de uma vez. */
export interface CelulaMatriz {
  usuario: string;
  metodo: string;
  status: number | null;
}

@Component({
  selector: 'app-opa-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson, RespostaGatewayView],
  templateUrl: './opa-page.html',
  host: { class: 'pagina', 'data-tipo': 'opa' },
})
export class OpaPage {
  private readonly api = inject(OpaApi);

  protected readonly personas = PERSONAS_OPA;
  protected readonly metodos = METODOS_OPA;
  protected readonly estado = signal<EstadoOpa | null>(null);
  protected readonly rego = signal('');
  protected readonly pedido = signal<PedidoTesteOpa>({
    usuario: 'carla',
    metodo: 'DELETE',
    caminho: '/opa/pedidos/1',
  });
  protected readonly teste = signal<TesteOpa | null>(null);
  protected readonly matriz = signal<CelulaMatriz[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly alterada = computed(() => this.rego() !== (this.estado()?.politica ?? ''));

  protected readonly valorDe = valorDe;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'opa (plugin)',
      cli: '{"opa":{"host":"http://opa:8181","policy":"lab/gateway","with_route":true,"send_headers_upstream":["X-Usuario","X-Papeis"]}}',
      descricao: 'A cada requisição, POST /v1/data/lab/gateway no OPA; allow decide.',
    },
    {
      endpoint: 'PUT /v1/policies/lab-gateway (OPA)',
      cli: 'docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://opa:8181/v1/policies/lab-gateway',
      descricao: 'A política carregada. A Admin do OPA fica só na rede interna.',
    },
    {
      endpoint: 'POST /v1/data/lab/gateway (OPA)',
      cli: 'docker run --rm --network apisix-lab_default curlimages/curl:8.17.0 -s http://opa:8181/v1/data/lab/gateway -d \'{"input":{"request":{"method":"GET","path":"/opa/pedidos","headers":{}}}}\'',
      descricao: 'A mesma consulta que o plugin faz, com um input escrito à mão.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        this.rego.set(r.dados.politica ?? '');
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof PedidoTesteOpa>(chave: K, valor: string): void {
    this.pedido.update((p) => ({ ...p, [chave]: valor }));
  }

  protected testar(pedido = this.pedido()): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.testar(pedido));
      this.teste.set(r.dados);
    });
  }

  /** As 12 combinações pessoa × método em GET/POST/PUT/DELETE /opa/pedidos/1. */
  protected testarTodos(): Promise<void> {
    return this.executar(async () => {
      const celulas: CelulaMatriz[] = [];
      for (const p of PERSONAS_OPA) {
        for (const metodo of METODOS_OPA) {
          const r = await firstValueFrom(
            this.api.testar({ usuario: p.usuario, metodo, caminho: '/opa/pedidos/1' }),
          );
          celulas.push({ usuario: p.usuario, metodo, status: r.dados.gateway.status });
        }
      }
      this.matriz.set(celulas);
    });
  }

  protected celula(usuario: string, metodo: string): number | null {
    return this.matriz().find((c) => c.usuario === usuario && c.metodo === metodo)?.status ?? null;
  }

  protected gravar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.gravar({ rego: this.rego() }));
      this.estado.set(r.dados);
      this.matriz.set([]);
      this.aviso.set('Política gravada no OPA: vale na próxima requisição, sem tocar no APISIX.');
    });
  }

  protected restaurar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.restaurar());
      this.estado.set(r.dados);
      this.rego.set(r.dados.politica ?? '');
      this.matriz.set([]);
      this.aviso.set('Política original restaurada.');
    });
  }

  /** Atalho do roteiro: o vendedor passa a poder apagar. */
  protected liberarVendedor(): void {
    this.rego.update((r) =>
      r.replace('"vendedor": {"GET", "POST"}', '"vendedor": {"GET", "POST", "DELETE"}'),
    );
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
