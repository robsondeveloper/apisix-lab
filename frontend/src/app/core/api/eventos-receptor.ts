import { DestroyRef, Service, inject, signal } from '@angular/core';
import { TerminalStore } from '../terminal/terminal-store';
import { EspelhoRecebido, EventoReceptor, LogRecebido } from './modelos';

const URL_EVENTOS = '/v1/receptor/eventos';
const LIMITE = 200;

/**
 * Assina o fluxo SSE do backend com o que o APISIX envia sozinho: lotes do http-logger e cópias do
 * proxy-mirror. Cada evento vai para o terminal (alvo EVENTO), mesmo sem ação na tela. Uma conexão só,
 * aberta pelo shell do app; o EventSource reconecta sozinho.
 */
@Service()
export class EventosReceptor {
  private readonly terminal = inject(TerminalStore);

  readonly conectado = signal(false);
  /** Logs recebidos desde que a página abriu (mais recentes primeiro). */
  readonly logs = signal<LogRecebido[]>([]);
  /** Cópias espelhadas recebidas desde que a página abriu (mais recentes primeiro). */
  readonly espelhos = signal<EspelhoRecebido[]>([]);

  constructor() {
    if (typeof EventSource === 'undefined') return;
    const fonte = new EventSource(URL_EVENTOS);
    fonte.onopen = () => this.conectado.set(true);
    fonte.onerror = () => this.conectado.set(false);
    fonte.onmessage = (mensagem: MessageEvent<string>) => {
      try {
        this.receber(JSON.parse(mensagem.data) as EventoReceptor);
      } catch {
        // mensagem malformada: ignora (o próximo evento chega normalmente)
      }
    };
    inject(DestroyRef).onDestroy(() => fonte.close());
  }

  receber(evento: EventoReceptor): void {
    if (evento.tipo === 'PING') return;
    if (evento.logs?.length) {
      const novos = [...evento.logs].reverse();
      this.logs.update((atuais) => [...novos, ...atuais].slice(0, LIMITE));
    }
    if (evento.espelho) {
      const espelho = evento.espelho;
      this.espelhos.update((atuais) => [espelho, ...atuais].slice(0, LIMITE));
    }
    if (evento.chamada) {
      this.terminal.registrar({
        metodo: 'SSE',
        url: `${URL_EVENTOS} · ${evento.resumo}`,
        status: evento.chamada.status,
        chamadas: [evento.chamada],
        duracaoMs: null,
        erro: null,
      });
    }
  }

  limpar(): void {
    this.logs.set([]);
    this.espelhos.set([]);
  }
}
