package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

/** Contagens pela Admin API. */
public record ApisixResumoDto(String versao, int plugins, int rotas, int upstreams, int servicos, int consumers, int globalRules,
                              int pluginConfigs) {
}
