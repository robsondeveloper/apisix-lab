import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Balanceamento, PedidoBalanceamento, Resultado } from '../../core/api/modelos';

@Service()
export class BalanceamentoApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<Balanceamento>>('/v1/balanceamento');
  }

  configurar(pedido: PedidoBalanceamento) {
    return this.http.put<Resultado<Balanceamento>>('/v1/balanceamento', pedido);
  }
}
