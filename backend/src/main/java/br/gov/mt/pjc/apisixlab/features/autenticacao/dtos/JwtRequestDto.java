package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Validade do JWT HS256 a gerar para o consumer lab-app. Negativo = já vencido. */
public record JwtRequestDto(@Min(value = -3600, message = "Mínimo -3600 s") @Max(value = 86400, message = "Máximo 86400 s") int expiraEmSegundos) {
}
