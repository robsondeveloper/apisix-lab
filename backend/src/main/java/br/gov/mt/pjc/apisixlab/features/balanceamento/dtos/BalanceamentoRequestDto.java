package br.gov.mt.pjc.apisixlab.features.balanceamento.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Como balancear o upstream lab-whoami. */
public record BalanceamentoRequestDto(
        @NotBlank(message = "Informe o tipo") @Pattern(regexp = "^(roundrobin|chash|least_conn|ewma)$", message = "Tipo: roundrobin, chash, least_conn ou ewma") String tipo,
        @Min(value = 0, message = "Peso mínimo 0") @Max(value = 100, message = "Peso máximo 100") int pesoV1,
        @Min(value = 0, message = "Peso mínimo 0") @Max(value = 100, message = "Peso máximo 100") int pesoV2,
        @Pattern(regexp = "^(remote_addr|http_x_cliente)$", message = "Chave do chash: remote_addr ou http_x_cliente") String chave,
        boolean healthCheckAtivo,
        boolean healthCheckPassivo) {
}
