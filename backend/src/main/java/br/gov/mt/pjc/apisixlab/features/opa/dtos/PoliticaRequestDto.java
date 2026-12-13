package br.gov.mt.pjc.apisixlab.features.opa.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Texto Rego da política lab-gateway. */
public record PoliticaRequestDto(@NotBlank(message = "Envie o texto da política") @Size(max = 20000, message = "Política de no máximo 20.000 caracteres") String rego) {
}
