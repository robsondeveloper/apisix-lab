import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  EstadoOpa,
  PedidoPolitica,
  PedidoTesteOpa,
  Resultado,
  TesteOpa,
} from '../../core/api/modelos';

@Service()
export class OpaApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoOpa>>('/v1/opa');
  }

  gravar(pedido: PedidoPolitica) {
    return this.http.put<Resultado<EstadoOpa>>('/v1/opa/politica', pedido);
  }

  restaurar() {
    return this.http.post<Resultado<EstadoOpa>>('/v1/opa/politica/restaurar', null);
  }

  testar(pedido: PedidoTesteOpa) {
    return this.http.post<Resultado<TesteOpa>>('/v1/opa/testar', pedido);
  }
}
