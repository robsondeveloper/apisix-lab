import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Logger, Metricas, PedidoLogger, Recebidos, Resultado } from '../../core/api/modelos';

@Service()
export class MetricasApi {
  private readonly http = inject(HttpClient);

  metricas() {
    return this.http.get<Resultado<Metricas>>('/v1/metricas');
  }

  logger() {
    return this.http.get<Resultado<Logger>>('/v1/metricas/logger');
  }

  configurarLogger(pedido: PedidoLogger) {
    return this.http.put<Resultado<Logger>>('/v1/metricas/logger', pedido);
  }

  recebidos() {
    return this.http.get<Resultado<Recebidos>>('/v1/receptor');
  }

  limparRecebidos() {
    return this.http.delete<Resultado<Recebidos>>('/v1/receptor');
  }
}
