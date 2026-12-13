package br.gov.mt.pjc.apisixlab.features.resiliencia.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Configuração de resiliência da rota lab-resiliencia. */
public record ResilienciaRequestDto(
        @Min(value = 1, message = "Timeout mínimo 1 s") @Max(value = 60, message = "Timeout máximo 60 s") int timeoutSegundos,
        @Min(value = 0, message = "Retries mínimo 0") @Max(value = 5, message = "Retries máximo 5") int retries,
        boolean disjuntor,
        @Min(value = 1, message = "Mínimo 1 falha") @Max(value = 20, message = "Máximo 20 falhas") int falhas,
        @Min(value = 3, message = "O APISIX exige pelo menos 3 s") @Max(value = 300, message = "Máximo 300 s") int maxDisjuntorSegundos,
        @Min(value = 200, message = "Código entre 200 e 599") @Max(value = 599, message = "Código entre 200 e 599") int codigoDisjuntor) {
}
