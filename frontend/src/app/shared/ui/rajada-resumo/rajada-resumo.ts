import { Component, computed, input } from '@angular/core';
import { Rajada } from '../../../core/api/modelos';
import { faixaStatus, formatarDuracao } from '../../../core/util/formatos';

export interface Fatia {
  nome: string;
  total: number;
  pct: number;
}

/** Contagem → fatias com porcentagem (ordenadas pelo nome), para as barras da distribuição. */
export function fatias(contagem: Record<string, number>): Fatia[] {
  const total = Object.values(contagem).reduce((a, b) => a + b, 0);
  return Object.entries(contagem)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([nome, n]) => ({ nome, total: n, pct: total ? Math.round((n / total) * 1000) / 10 : 0 }));
}

/** Resultado de uma rajada: contagem por status, distribuição por servidor e a sequência de status. */
@Component({
  selector: 'app-rajada-resumo',
  template: `
    <div class="resultado">
      <p class="topo">
        <span class="resultado__rotulo">{{ rotulo() }}</span>
        <span>{{ rajada().total }} requisições em {{ duracao() }}</span>
        @for (s of status(); track s.nome) {
          <span class="status-http" [attr.data-faixa]="faixa(s.nome)"
            >{{ s.nome }} × {{ s.total }}</span
          >
        }
      </p>
      @if (servidores().length) {
        <dl class="barras">
          @for (s of servidores(); track s.nome) {
            <div class="barra">
              <dt>{{ s.nome }}</dt>
              <dd>
                <span class="barra__trilho" aria-hidden="true"
                  ><span class="barra__valor" [style.width.%]="s.pct"></span
                ></span>
                <span class="mono">{{ s.total }} ({{ s.pct }}%)</span>
              </dd>
            </div>
          }
        </dl>
      }
      <ol class="sequencia" aria-label="Status de cada requisição, na ordem">
        @for (r of rajada().respostas; track $index) {
          <li
            class="status-http"
            [attr.data-faixa]="faixa(r.status)"
            [attr.title]="r.servidor ?? ''"
          >
            {{ r.status }}{{ r.servidor ? ' ' + r.servidor : '' }}
          </li>
        }
      </ol>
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
      margin: 0 0 10px;
    }
    .barras {
      display: grid;
      gap: 6px;
      margin: 0 0 10px;
    }
    .barra {
      display: grid;
      grid-template-columns: 6rem 1fr;
      align-items: center;
      gap: 10px;
    }
    .barra dt {
      font-family: var(--fonte-mono);
      font-weight: 700;
    }
    .barra dd {
      display: flex;
      align-items: center;
      gap: 10px;
      margin: 0;
    }
    .barra__trilho {
      flex: 1;
      height: 12px;
      border-radius: 6px;
      background: var(--superficie-2);
      overflow: hidden;
    }
    .barra__valor {
      display: block;
      height: 100%;
      background: var(--cor-tipo);
    }
    .sequencia {
      display: flex;
      flex-wrap: wrap;
      gap: 4px;
      list-style: none;
      margin: 0;
      padding: 0;
    }
    .sequencia .status-http {
      min-width: 0;
      font-size: 0.72rem;
    }
  `,
})
export class RajadaResumo {
  readonly rajada = input.required<Rajada>();
  readonly rotulo = input('Rajada');

  protected readonly duracao = computed(() => formatarDuracao(this.rajada().duracaoMs));
  protected readonly status = computed(() => fatias(this.rajada().porStatus));
  protected readonly servidores = computed(() => fatias(this.rajada().porServidor));

  protected faixa(status: string | number): string {
    return faixaStatus(Number(status));
  }
}
