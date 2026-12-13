package br.gov.mt.pjc.apisixlab.features.canary.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** peso (traffic-split por peso), cabecalho (X-Canary: sim → v2) ou blue-green (troca o upstream da rota). */
public record CanaryRequestDto(
        @NotBlank(message = "Informe o modo") @Pattern(regexp = "^(peso|cabecalho|blue-green)$", message = "Modo: peso, cabecalho ou blue-green") String modo,
        @Min(value = 0, message = "Peso mínimo 0") @Max(value = 100, message = "Peso máximo 100") int pesoV2,
        @Pattern(regexp = "^(v1|v2)$", message = "Upstream ativo: v1 ou v2") String upstreamAtivo,
        boolean espelho) {
}
