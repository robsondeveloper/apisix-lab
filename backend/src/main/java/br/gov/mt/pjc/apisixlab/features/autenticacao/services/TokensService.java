package br.gov.mt.pjc.apisixlab.features.autenticacao.services;

import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.TokenGeradoDto;
import br.gov.mt.pjc.apisixlab.shared.constants.Lab;
import br.gov.mt.pjc.apisixlab.shared.keycloak.KeycloakClient;
import br.gov.mt.pjc.apisixlab.shared.util.JwtUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;

/** Tokens usados nos módulos 6 e 7: HS256 do consumer lab-app e tokens das personas no Keycloak. */
@ApplicationScoped
public class TokensService {

    @Inject
    KeycloakClient keycloak;

    @Inject
    JsonMapper json;

    /**
     * JWT HS256 com o segredo do consumer lab-app. O claim "key" diz ao jwt-auth qual consumer procurar
     * (key_claim_name); a assinatura prova que quem gerou conhece o segredo.
     */
    public TokenGeradoDto jwtApp(int expiraEmSegundos) {
        long agora = Instant.now().getEpochSecond();
        ObjectNode payload = json.createObjectNode();
        payload.put("key", Lab.JWT_KEY_APP);
        payload.put("sub", Lab.CONSUMER_APP);
        payload.put("iat", agora);
        payload.put("exp", agora + expiraEmSegundos);
        String token = JwtUtils.assinarHs256(json, payload, Lab.JWT_SEGREDO_APP);
        return new TokenGeradoDto(token, JwtUtils.parte(json, token, 0), payload);
    }

    /** Token de uma persona (grant password pelo client teste-ropc ou teste-ropc-curto). */
    public TokenGeradoDto keycloak(String usuario, boolean curto) {
        Lab.Persona persona = Lab.persona(usuario);
        String token = keycloak.tokenUsuario(curto ? Lab.CLIENT_ROPC_CURTO : Lab.CLIENT_ROPC, persona.usuario(), persona.senha())
                .path("access_token").asString();
        if (curto) {
            esperar(Lab.VIDA_TOKEN_CURTO_SEGUNDOS * 1000L + 1500);
        }
        return new TokenGeradoDto(token, JwtUtils.parte(json, token, 0), JwtUtils.parte(json, token, 1));
    }

    private static void esperar(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
