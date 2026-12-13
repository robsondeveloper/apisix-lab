import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { EstadoCanary, PedidoCanary, Recebidos, Resultado } from '../../core/api/modelos';

@Service()
export class CanaryApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoCanary>>('/v1/canary');
  }

  configurar(pedido: PedidoCanary) {
    return this.http.put<Resultado<EstadoCanary>>('/v1/canary', pedido);
  }

  recebidos() {
    return this.http.get<Resultado<Recebidos>>('/v1/receptor');
  }

  limparRecebidos() {
    return this.http.delete<Resultado<Recebidos>>('/v1/receptor');
  }
}
