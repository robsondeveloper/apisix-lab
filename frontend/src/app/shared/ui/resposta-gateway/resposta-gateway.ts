import { Component, computed, input } from '@angular/core';
import { RespostaGateway } from '../../../core/api/modelos';
import { faixaStatus, formatarDuracao } from '../../../core/util/formatos';

/** Corpo legível: JSON indentado quando dá, texto cru quando não. */
export function corpoLegivel(corpo: string | null | undefined): string {
  if (!corpo) return '(sem corpo)';
  try {
    return JSON.stringify(JSON.parse(corpo), null, 2);
  } catch {
    return corpo.trimEnd();
  }
}

/** Uma resposta do gateway: status, quem respondeu (upstream ou o próprio APISIX), cabeçalhos e corpo. */
@Component({
  selector: 'app-resposta-gateway',
  template: `
    <div class="resultado">
      <p class="topo">
        <span class="resultado__rotulo">{{ rotulo() }}</span>
        <code>{{ resposta().metodo }} {{ resposta().caminho }}</code>
        <span class="status-http" [attr.data-faixa]="faixa()">{{ resposta().status }}</span>
        <span class="fraco">{{ duracao() }}</span>
        @if (resposta().recusadaPeloGateway) {
          <span class="badge badge--alerta">respondida pelo próprio APISIX</span>
        } @else {
          <span class="badge badge--ok"
            >veio do upstream{{ resposta().servidor ? ' · ' + resposta().servidor : '' }}</span
          >
        }
      </p>
      @if (cabecalhos().length) {
        <dl class="pares cabecalhos">
          @for (c of cabecalhos(); track c[0]) {
            <dt>
              <code>{{ c[0] }}</code>
            </dt>
            <dd>
              <code>{{ c[1] }}</code>
            </dd>
          }
        </dl>
      }
      <pre
        class="bloco-codigo"
        tabindex="0"
        [attr.aria-label]="'Corpo da resposta ' + resposta().status"
        >{{ corpo() }}</pre>
    </div>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }
    .topo {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;
      margin: 0 0 8px;
    }
    .cabecalhos {
      font-size: 0.8rem;
      margin-bottom: 8px;
    }
    pre {
      max-height: 18rem;
      overflow: auto;
    }
  `,
})
export class RespostaGatewayView {
  readonly resposta = input.required<RespostaGateway>();
  readonly rotulo = input('Resposta');

  protected readonly faixa = computed(() => faixaStatus(this.resposta().status));
  protected readonly duracao = computed(() => formatarDuracao(this.resposta().duracaoMs));
  protected readonly cabecalhos = computed(() => Object.entries(this.resposta().cabecalhos ?? {}));
  protected readonly corpo = computed(() => corpoLegivel(this.resposta().corpo));
}
