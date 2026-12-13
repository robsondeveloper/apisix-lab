package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

/** Uma dependência do lab e se ela respondeu. */
public record DependenciaDto(String nome, boolean disponivel, String detalhe) {
}
