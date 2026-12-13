import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { GatewayApi } from '../../../core/api/gateway-api';
import {
  EstadoResiliencia,
  PedidoResiliencia,
  Rajada,
  RespostaGateway,
} from '../../../core/api/modelos';
import { mensagemDeErro } from '../../../core/util/erros';
import { marcadoDe, numeroDe } from '../../../core/util/eventos-dom';
import { PaginaCabecalho } from '../../../shared/ui/pagina-cabecalho/pagina-cabecalho';
import { RajadaResumo } from '../../../shared/ui/rajada-resumo/rajada-resumo';
import { RespostaGatewayView } from '../../../shared/ui/resposta-gateway/resposta-gateway';
import { EndpointDoc, TabelaEndpoints } from '../../../shared/ui/tabela-endpoints/tabela-endpoints';
import { VisorJson } from '../../../shared/ui/visor-json/visor-json';
import { ResilienciaApi } from '../resiliencia-api';

export function formDoEstado(e: EstadoResiliencia): PedidoResiliencia {
  return {
    timeoutSegundos: e.timeoutSegundos,
    retries: e.retries,
    disjuntor: e.disjuntor,
    falhas: e.falhas,
    maxDisjuntorSegundos: e.maxDisjuntorSegundos,
    codigoDisjuntor: e.codigoDisjuntor,
  };
}

@Component({
  selector: 'app-resiliencia-page',
  imports: [PaginaCabecalho, TabelaEndpoints, VisorJson, RespostaGatewayView, RajadaResumo],
  templateUrl: './resiliencia-page.html',
  host: { class: 'pagina', 'data-tipo': 'resiliencia' },
})
export class ResilienciaPage {
  private readonly api = inject(ResilienciaApi);
  private readonly gateway = inject(GatewayApi);

  protected readonly estado = signal<EstadoResiliencia | null>(null);
  protected readonly form = signal<PedidoResiliencia>({
    timeoutSegundos: 1,
    retries: 0,
    disjuntor: true,
    falhas: 3,
    maxDisjuntorSegundos: 10,
    codigoDisjuntor: 503,
  });
  protected readonly resposta = signal<RespostaGateway | null>(null);
  protected readonly rajada = signal<Rajada | null>(null);
  protected readonly ocupado = signal(false);
  protected readonly erro = signal<string | null>(null);
  protected readonly aviso = signal<string | null>(null);

  protected readonly numeroDe = numeroDe;
  protected readonly marcadoDe = marcadoDe;

  protected readonly endpoints: EndpointDoc[] = [
    {
      endpoint: 'timeout (rota)',
      cli: 'curl -s -o /dev/null -w "%{http_code} %{time_total}s\\n" http://localhost:39080/resiliencia/delay/3',
      descricao: 'Timeout de connect/send/read na rota: o APISIX desiste e devolve 504.',
    },
    {
      endpoint: 'retries (upstream)',
      cli: 'curl -sI http://localhost:39080/resiliencia/delay/3 | grep -i x-apisix-upstream-status',
      descricao:
        'Quantas vezes tentar de novo. X-APISIX-Upstream-Status lista o status de cada tentativa.',
    },
    {
      endpoint: 'api-breaker',
      cli: 'for i in $(seq 6); do curl -s -o /dev/null -w "%{http_code} " http://localhost:39080/resiliencia/status/500; done',
      descricao: 'Depois de N respostas ruins, o circuito abre e o APISIX responde sozinho.',
    },
  ];

  constructor() {
    this.carregar();
  }

  protected carregar(): void {
    this.api.estado().subscribe({
      next: (r) => {
        this.estado.set(r.dados);
        this.form.set(formDoEstado(r.dados));
      },
      error: (e) => this.erro.set(mensagemDeErro(e)),
    });
  }

  protected campo<K extends keyof PedidoResiliencia>(chave: K, valor: PedidoResiliencia[K]): void {
    this.form.update((f) => ({ ...f, [chave]: valor }));
  }

  protected aplicar(): Promise<void> {
    return this.executar(async () => {
      const r = await firstValueFrom(this.api.configurar(this.form()));
      this.estado.set(r.dados);
      this.aviso.set('Rota e upstream lab-resiliencia atualizados.');
    });
  }

  protected lenta(segundos: number): Promise<void> {
    return this.executar(async () => {
      this.rajada.set(null);
      const r = await firstValueFrom(
        this.gateway.requisicao({ metodo: 'GET', caminho: `/resiliencia/delay/${segundos}` }),
      );
      this.resposta.set(r.dados);
    });
  }

  protected falhas(): Promise<void> {
    return this.executar(async () => {
      this.resposta.set(null);
      const r = await firstValueFrom(
        this.gateway.rajada({ metodo: 'GET', caminho: '/resiliencia/status/500', quantidade: 6 }),
      );
      this.rajada.set(r.dados);
    });
  }

  protected saudavel(): Promise<void> {
    return this.executar(async () => {
      this.rajada.set(null);
      const r = await firstValueFrom(
        this.gateway.requisicao({ metodo: 'GET', caminho: '/resiliencia/status/200' }),
      );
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
