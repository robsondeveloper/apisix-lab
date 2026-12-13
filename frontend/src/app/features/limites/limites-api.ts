import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { ChaveValkey, EstadoLimites, PedidoLimites, Resultado } from '../../core/api/modelos';

@Service()
export class LimitesApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoLimites>>('/v1/limites');
  }

  configurar(pedido: PedidoLimites) {
    return this.http.put<Resultado<EstadoLimites>>('/v1/limites', pedido);
  }

  valkey() {
    return this.http.get<Resultado<ChaveValkey[]>>('/v1/limites/valkey');
  }
}
