package br.gov.mt.pjc.apisixlab.features.rotas.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Serviço: upstream + (opcional) um prefixo que o proxy-rewrite tira do caminho. */
public record ServicoRequestDto(
        @NotBlank(message = "Informe o upstream") @Pattern(regexp = Padroes.ID_LAB, message = Padroes.MENSAGEM_ID_LAB) String upstreamId,
        @Pattern(regexp = "^(/[a-z0-9-]{1,30})?$", message = "Prefixo inválido (ex.: /loja)") String prefixoRemovido) {
}
