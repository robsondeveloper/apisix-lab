package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

import java.util.Map;

/** Revisão do etcd e chaves sob /apisix/ por tipo. */
public record EtcdResumoDto(long revisao, int chaves, Map<String, Integer> porTipo) {
}
