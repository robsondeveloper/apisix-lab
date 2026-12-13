import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { EventosReceptor } from './core/api/eventos-receptor';
import { TerminalStore } from './core/terminal/terminal-store';
import { Navegacao } from './layout/navegacao/navegacao';
import { StatusServidor } from './layout/status-servidor';
import { TerminalDock } from './layout/terminal-dock/terminal-dock';

const CONSULTA_CELULAR = '(max-width: 899px)';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, Navegacao, TerminalDock, StatusServidor],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly terminal = inject(TerminalStore);
  /** Abre o SSE uma vez: o que o APISIX envia ao backend chega ao terminal em qualquer tela. */
  private readonly eventos = inject(EventosReceptor);
  protected readonly menuAberto = signal(false);
  private readonly celular = signal(false);

  /** No celular, a navegação fechada sai da ordem de foco (inert). */
  protected readonly navInerte = computed(() => this.celular() && !this.menuAberto());

  constructor() {
    const consulta = window.matchMedia(CONSULTA_CELULAR);
    this.celular.set(consulta.matches);
    const aoMudar = (evento: MediaQueryListEvent) => {
      this.celular.set(evento.matches);
      if (!evento.matches) this.menuAberto.set(false);
    };
    consulta.addEventListener('change', aoMudar);
    inject(DestroyRef).onDestroy(() => consulta.removeEventListener('change', aoMudar));
  }
}
