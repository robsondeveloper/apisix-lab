package br.gov.mt.pjc.apisixlab.features.console.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Uma requisição livre à Admin API (caminho sob /apisix/admin) ou ao gateway. */
public record ConsoleRequestDto(
        @NotBlank(message = "Informe o destino") @Pattern(regexp = "^(ADMIN|GATEWAY)$", message = "Destino: ADMIN ou GATEWAY") String destino,
        @NotBlank(message = "Informe o método") @Pattern(regexp = "^(GET|POST|PUT|PATCH|DELETE|HEAD|OPTIONS)$", message = "Método HTTP inválido") String metodo,
        @NotBlank(message = "Informe o caminho") @Size(max = 300, message = "Caminho de no máximo 300 caracteres")
        @Pattern(regexp = "^/[A-Za-z0-9/_.~%?&=,:+-]*$", message = "Caminho inválido: comece com / e use só caracteres de URL") String caminho,
        @Size(max = 20, message = "No máximo 20 cabeçalhos") Map<String, String> cabecalhos,
        @Size(max = 20000, message = "Corpo de no máximo 20.000 caracteres") String corpo) {

    public Map<String, String> cabecalhosOuVazio() {
        return cabecalhos == null ? Map.of() : cabecalhos;
    }
}
