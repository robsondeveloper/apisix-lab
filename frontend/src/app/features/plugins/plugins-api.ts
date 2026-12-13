import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import {
  EstadoPlugins,
  Json,
  PedidoGlobal,
  PedidoPluginsRota,
  Resultado,
} from '../../core/api/modelos';

@Service()
export class PluginsApi {
  private readonly http = inject(HttpClient);

  estado() {
    return this.http.get<Resultado<EstadoPlugins>>('/v1/plugins');
  }

  rota(pedido: PedidoPluginsRota) {
    return this.http.put<Resultado<EstadoPlugins>>('/v1/plugins/rota', pedido);
  }

  global(pedido: PedidoGlobal) {
    return this.http.put<Resultado<EstadoPlugins>>('/v1/plugins/global', pedido);
  }

  schema(nome: string) {
    return this.http.get<Resultado<Json>>(`/v1/plugins/schema/${encodeURIComponent(nome)}`);
  }
}
