package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Rota a gravar: exatamente um entre upstreamId e servicoId. */
public record RotaRequestDto(
        @NotBlank(message = "Informe a uri") @Pattern(regexp = Padroes.URI_ROTA, message = Padroes.MENSAGEM_URI_ROTA) String uri,
        @Size(max = 7, message = "No máximo 7 métodos") List<@Pattern(regexp = Padroes.METODO, message = Padroes.MENSAGEM_METODO) String> metodos,
        @Pattern(regexp = Padroes.HOST, message = Padroes.MENSAGEM_HOST) String host,
        @Pattern(regexp = Padroes.ID_LAB, message = "Upstream: " + Padroes.MENSAGEM_ID_LAB) String upstreamId,
        @Pattern(regexp = Padroes.ID_LAB, message = "Serviço: " + Padroes.MENSAGEM_ID_LAB) String servicoId) {
}
