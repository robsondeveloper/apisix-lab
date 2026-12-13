package br.gov.mt.pjc.apisixlab.features.gateway.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Várias requisições iguais pelo gateway (em sequência ou simultâneas). */
public record RajadaRequestDto(
        @NotBlank(message = "Informe o método") @Pattern(regexp = Padroes.METODO, message = Padroes.MENSAGEM_METODO) String metodo,
        @NotBlank(message = "Informe o caminho") @Pattern(regexp = Padroes.CAMINHO, message = Padroes.MENSAGEM_CAMINHO) String caminho,
        @Min(value = 1, message = "Pelo menos 1 requisição") @Max(value = 100, message = "No máximo 100 requisições") int quantidade,
        boolean concorrentes,
        @Size(max = 20, message = "No máximo 20 cabeçalhos") Map<String, String> cabecalhos) {

    public Map<String, String> cabecalhosOuVazio() {
        return cabecalhos == null ? Map.of() : cabecalhos;
    }
}
