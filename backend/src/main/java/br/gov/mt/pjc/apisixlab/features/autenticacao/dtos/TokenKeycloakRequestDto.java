package br.gov.mt.pjc.apisixlab.features.autenticacao.dtos;

import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Token de uma persona pelo Keycloak; curto = client teste-ropc-curto (5 s) e espera vencer. */
public record TokenKeycloakRequestDto(
        @NotBlank(message = "Informe o usuário") @Pattern(regexp = Padroes.PERSONA, message = Padroes.MENSAGEM_PERSONA) String usuario,
        boolean curto) {
}
