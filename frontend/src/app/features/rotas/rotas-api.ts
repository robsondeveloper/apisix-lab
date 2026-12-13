import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  Json,
  PedidoRota,
  PedidoServico,
  Recursos,
  Remocao,
  Resultado,
  RotaGravada,
} from '../../core/api/modelos';

@Service()
export class RotasApi {
  private readonly http = inject(HttpClient);

  listar() {
    return this.http.get<Resultado<Recursos>>('/v1/rotas');
  }

  gravar(id: string, pedido: PedidoRota) {
    return this.http.put<Resultado<RotaGravada>>(`/v1/rotas/${encodeURIComponent(id)}`, pedido);
  }

  apagar(id: string) {
    return this.http.delete<Resultado<Remocao>>(`/v1/rotas/${encodeURIComponent(id)}`);
  }

  gravarServico(id: string, pedido: PedidoServico) {
    return this.http.put<Resultado<Json>>(`/v1/rotas/servicos/${encodeURIComponent(id)}`, pedido);
  }

  apagarServico(id: string) {
    return this.http.delete<Resultado<Remocao>>(`/v1/rotas/servicos/${encodeURIComponent(id)}`);
  }
}
