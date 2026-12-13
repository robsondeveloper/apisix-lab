package br.gov.mt.pjc.apisixlab.features.sistema.dtos;

/** Persona do Keycloak, com a senha (APENAS PARA ESTUDO). */
public record PersonaDto(String usuario, String senha, String papel, String descricao) {
}
