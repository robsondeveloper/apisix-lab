import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { EstadoResiliencia, PedidoResiliencia, Resultado } from '../../core/api/modelos';

@Service()
export class ResilienciaApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoResiliencia>>('/v1/resiliencia');
  }

  configurar(pedido: PedidoResiliencia) {
    return this.http.put<Resultado<EstadoResiliencia>>('/v1/resiliencia', pedido);
  }
}
