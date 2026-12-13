package br.gov.mt.pjc.apisixlab.features.plugins.dtos;

import jakarta.validation.constraints.Pattern;

/** Global rule lab-plugins-global: response-rewrite com X-Gateway: valor. */
public record GlobalRequestDto(boolean ativo, @Pattern(regexp = "^[A-Za-z0-9 _.-]{1,40}$", message = "Valor: até 40 letras, números, espaço, _ . ou -") String valor) {
}
