package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

/** Latência do openid-connect validando por JWKS (local) × introspecção (pergunta ao Keycloak a cada vez). */
public record ComparacaoDto(MedicaoDto jwks, MedicaoDto introspeccao) {
}
