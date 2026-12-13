package br.gov.mt.pjc.apisixlab.features.limites.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Plugin de limite da rota lab-limites e seus parâmetros (só os do plugin escolhido são usados). */
public record LimitesRequestDto(
        @NotBlank(message = "Informe o plugin") @Pattern(regexp = "^(limit-count|limit-req|limit-conn)$", message = "Plugin: limit-count, limit-req ou limit-conn") String plugin,
        @Pattern(regexp = "^(local|redis)$", message = "Política: local ou redis") String politica,
        @Min(value = 1, message = "Quantidade mínima 1") @Max(value = 1000, message = "Quantidade máxima 1000") Integer quantidade,
        @Min(value = 1, message = "Janela mínima 1 s") @Max(value = 3600, message = "Janela máxima 3600 s") Integer janelaSegundos,
        @Min(value = 1, message = "Taxa mínima 1 req/s") @Max(value = 100, message = "Taxa máxima 100 req/s") Integer taxa,
        @Min(value = 0, message = "Burst mínimo 0") @Max(value = 100, message = "Burst máximo 100") Integer burst,
        @Min(value = 1, message = "Mínimo 1 conexão") @Max(value = 100, message = "Máximo 100 conexões") Integer conexoes) {
}
