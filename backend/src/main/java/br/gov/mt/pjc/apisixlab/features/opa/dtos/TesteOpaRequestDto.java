package br.gov.mt.pjc.apisixlab.features.opa.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Uma persona fazendo uma requisição pela rota lab-opa. */
public record TesteOpaRequestDto(
        @NotBlank(message = "Informe o usuário") @Pattern(regexp = Padroes.PERSONA, message = Padroes.MENSAGEM_PERSONA) String usuario,
        @NotBlank(message = "Informe o método") @Pattern(regexp = "^(GET|POST|PUT|DELETE)$", message = "Método: GET, POST, PUT ou DELETE") String metodo,
        @NotBlank(message = "Informe o caminho") @Pattern(regexp = "^/opa(/[a-z0-9-]{1,30}){0,3}/?$", message = "Caminho sob /opa (ex.: /opa/pedidos/1)") String caminho) {
}
