import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Credenciais, Preparacao, Resultado, Status } from '../../core/api/modelos';

@Service()
export class SistemaApi {
  private readonly http = inject(HttpClient);

  status() {
    return this.http.get<Resultado<Status>>('/v1/sistema/status');
  }

  preparar() {
    return this.http.post<Resultado<Preparacao>>('/v1/sistema/preparar', null);
  }

  recriar() {
    return this.http.post<Resultado<Preparacao>>('/v1/sistema/recriar', null);
  }

  credenciais() {
    return this.http.get<Resultado<Credenciais>>('/v1/sistema/credenciais');
  }
}
