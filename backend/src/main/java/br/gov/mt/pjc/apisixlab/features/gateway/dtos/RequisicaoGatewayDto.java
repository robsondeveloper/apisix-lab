package br.gov.mt.pjc.apisixlab.features.gateway.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Uma requisição pelo gateway. */
public record RequisicaoGatewayDto(
        @NotBlank(message = "Informe o método") @Pattern(regexp = Padroes.METODO, message = Padroes.MENSAGEM_METODO) String metodo,
        @NotBlank(message = "Informe o caminho") @Pattern(regexp = Padroes.CAMINHO, message = Padroes.MENSAGEM_CAMINHO) String caminho,
        @Size(max = 20, message = "No máximo 20 cabeçalhos") Map<String, String> cabecalhos,
        @Size(max = 20000, message = "Corpo de no máximo 20.000 caracteres") String corpo) {

    public Map<String, String> cabecalhosOuVazio() {
        return cabecalhos == null ? Map.of() : cabecalhos;
    }
}
