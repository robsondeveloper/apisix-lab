package br.gov.mt.pjc.apisixlab.features.autenticacao.resources;

import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.AutenticacaoRequestDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.ComparacaoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.CompararRequestDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.EstadoAutenticacaoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.JwtRequestDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.TokenGeradoDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.dtos.TokenKeycloakRequestDto;
import br.gov.mt.pjc.apisixlab.features.autenticacao.services.AutenticacaoService;
import br.gov.mt.pjc.apisixlab.features.autenticacao.services.TokensService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/autenticacao")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Autenticação", description = "Módulo 6: key-auth, basic-auth, jwt-auth e openid-connect (Keycloak) na rota lab-auth")
public class AutenticacaoResource {

    @Inject
    AutenticacaoService service;

    @Inject
    TokensService tokens;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Como a rota lab-auth está protegida e os consumers cadastrados")
    public ResultadoDto<EstadoAutenticacaoDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Trocar a proteção da rota lab-auth (PUT /apisix/admin/routes/lab-auth)")
    public ResultadoDto<EstadoAutenticacaoDto> configurar(@Valid @NotNull(message = "Envie o modo") AutenticacaoRequestDto pedido) {
        return registro.resultado(service.configurar(pedido));
    }

    @POST
    @Path("/jwt")
    @Operation(summary = "Gerar um JWT HS256 para o consumer lab-app (o jwt-auth não tem mais endpoint de assinatura)")
    public ResultadoDto<TokenGeradoDto> jwt(@Valid @NotNull(message = "Envie a validade") JwtRequestDto pedido) {
        return registro.resultado(tokens.jwtApp(pedido.expiraEmSegundos()));
    }

    @POST
    @Path("/keycloak/token")
    @Operation(summary = "Token de uma persona no Keycloak (grant password pelo client teste-ropc)")
    public ResultadoDto<TokenGeradoDto> tokenKeycloak(@Valid @NotNull(message = "Envie o usuário") TokenKeycloakRequestDto pedido) {
        return registro.resultado(tokens.keycloak(pedido.usuario(), pedido.curto()));
    }

    @POST
    @Path("/comparar")
    @Operation(summary = "Comparar a latência do openid-connect com JWKS × introspecção (10 requisições cada)")
    public ResultadoDto<ComparacaoDto> comparar(@Valid @NotNull(message = "Envie o usuário") CompararRequestDto pedido) {
        return registro.resultado(service.comparar(pedido.usuario()));
    }
}
