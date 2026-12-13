import { DatePipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  ElementRef,
  afterRenderEffect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { Chamada } from '../../core/api/modelos';
import { TerminalStore } from '../../core/terminal/terminal-store';
import {
  faixaLatencia,
  formatarDuracao,
  formatarJson,
  larguraLatencia,
} from '../../core/util/formatos';

const PROMPT: Record<Chamada['alvo'], string> = {
  APISIX_ADMIN: 'admin>',
  APISIX_CONTROL: 'ctl>',
  GATEWAY: 'gw>',
  ETCD: 'etcd>',
  VALKEY: 'valkey>',
  KEYCLOAK: 'kc>',
  OPA: 'opa>',
  PROMETHEUS: 'prom>',
  EVENTO: 'sse>',
};

/**
 * O "fio": cada chamada à API do lab e, dentro dela, cada requisição que o backend fez à Admin API, à
 * Control API, ao gateway, ao etcd, ao Valkey, ao Keycloak, ao OPA e ao exportador Prometheus (com o curl,
 * o etcdctl ou o valkey-cli equivalente), e o que o APISIX enviou sozinho ao backend (logs, espelho).
 */
@Component({
  selector: 'app-terminal-dock',
  imports: [DatePipe],
  templateUrl: './terminal-dock.html',
  styleUrl: './terminal-dock.scss',
  host: { role: 'region', 'aria-label': 'Terminal das chamadas' },
})
export class TerminalDock {
  protected readonly terminal = inject(TerminalStore);
  private readonly log = viewChild<ElementRef<HTMLElement>>('log');

  protected readonly formatarDuracao = formatarDuracao;
  protected readonly larguraLatencia = larguraLatencia;
  protected readonly faixaLatencia = faixaLatencia;
  protected readonly formatarJson = formatarJson;

  /** Entradas recolhidas pelo aluno (por padrão todas aparecem abertas). */
  protected readonly recolhidas = signal<ReadonlySet<number>>(new Set());
  /** Qual CLI acabou de ser copiada ("entrada-indice"), para o retorno visual. */
  protected readonly copiada = signal<string | null>(null);
  private timerCopia: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.timerCopia));
    // Sempre mostra a entrada mais recente (rolagem para o fim) quando chega algo novo.
    afterRenderEffect(() => {
      this.terminal.entradas();
      const elemento = this.log()?.nativeElement;
      if (elemento) {
        elemento.scrollTop = elemento.scrollHeight;
      }
    });
  }

  protected alternarEntrada(id: number): void {
    this.recolhidas.update((atual) => {
      const novo = new Set(atual);
      if (novo.has(id)) novo.delete(id);
      else novo.add(id);
      return novo;
    });
  }

  protected async copiarCli(chamada: Chamada, chave: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(chamada.cli ?? '');
      this.copiada.set(chave);
      clearTimeout(this.timerCopia);
      this.timerCopia = setTimeout(() => this.copiada.set(null), 1600);
    } catch {
      this.copiada.set(null);
    }
  }

  protected prompt(chamada: Chamada): string {
    return PROMPT[chamada.alvo] ?? '>';
  }

  protected classeStatus(status: number | null): string {
    if (status === null) return 'status status--erro';
    if (status === 429) return 'status status--alerta';
    return status < 400 ? 'status status--ok' : 'status status--erro';
  }

  /** Linha secundária da chamada: "POST /v1/data/lab/api/decisao → 200 · anônimo · 3 ms". */
  protected detalhe(chamada: Chamada): string {
    const partes = [`${chamada.metodo} ${chamada.caminho}`];
    if (chamada.status !== null) partes[0] += ` → ${chamada.status}`;
    if (chamada.identidade) partes.push(chamada.identidade);
    partes.push(formatarDuracao(chamada.duracaoMs));
    return partes.join(' · ');
  }
}
