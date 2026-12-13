package br.gov.mt.pjc.apisixlab.features.plugins.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Um cabeçalho a definir (proxy-rewrite ou response-rewrite). */
public record CabecalhoDto(
        @NotBlank(message = "Informe o nome do cabeçalho") @Pattern(regexp = Padroes.CABECALHO, message = Padroes.MENSAGEM_CABECALHO) String nome,
        @NotBlank(message = "Informe o valor do cabeçalho") @Size(max = 100, message = "Valor de no máximo 100 caracteres") String valor) {
}
