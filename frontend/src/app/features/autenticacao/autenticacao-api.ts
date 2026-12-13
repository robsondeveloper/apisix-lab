import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  Comparacao,
  EstadoAutenticacao,
  PedidoAutenticacao,
  PedidoComparar,
  PedidoJwt,
  PedidoTokenKeycloak,
  Resultado,
  TokenGerado,
} from '../../core/api/modelos';

@Service()
export class AutenticacaoApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoAutenticacao>>('/v1/autenticacao');
  }

  configurar(pedido: PedidoAutenticacao) {
    return this.http.put<Resultado<EstadoAutenticacao>>('/v1/autenticacao', pedido);
  }

  jwt(pedido: PedidoJwt) {
    return this.http.post<Resultado<TokenGerado>>('/v1/autenticacao/jwt', pedido);
  }

  tokenKeycloak(pedido: PedidoTokenKeycloak) {
    return this.http.post<Resultado<TokenGerado>>('/v1/autenticacao/keycloak/token', pedido);
  }

  comparar(pedido: PedidoComparar) {
    return this.http.post<Resultado<Comparacao>>('/v1/autenticacao/comparar', pedido);
  }
}
