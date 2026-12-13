import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { PedidoConsole, RespostaConsole, Resultado } from '../../core/api/modelos';

@Service()
export class ConsoleApi {
  private readonly http = inject(HttpClient);

  executar(pedido: PedidoConsole) {
    return this.http.post<Resultado<RespostaConsole>>('/v1/console', pedido);
  }
}
