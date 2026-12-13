package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

import java.util.List;

/** Visão geral da tela Início. */
public record StatusDto(ApisixResumoDto apisix, EtcdResumoDto etcd, List<DependenciaDto> dependencias, long eventosRecebidos) {
}
