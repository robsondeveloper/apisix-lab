import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  ListaEtcd,
  ChaveEtcd,
  PedidoRajada,
  Rajada,
  RequisicaoGateway,
  Resultado,
  RespostaGateway,
} from './modelos';

/** Requisições pelo gateway (todas as telas) e leitura do etcd. */
@Service()
export class GatewayApi {
  private readonly http = inject(HttpClient);

  requisicao(pedido: RequisicaoGateway) {
    return this.http.post<Resultado<RespostaGateway>>('/v1/gateway/requisicao', pedido);
  }

  rajada(pedido: PedidoRajada) {
    return this.http.post<Resultado<Rajada>>('/v1/gateway/rajada', pedido);
  }

  chavesEtcd(prefixo: string) {
    return this.http.get<Resultado<ListaEtcd>>('/v1/etcd/chaves', { params: { prefixo } });
  }

  chaveEtcd(chave: string) {
    return this.http.get<Resultado<ChaveEtcd>>('/v1/etcd/chave', { params: { chave } });
  }
}
