package br.gov.mt.pjc.apisixlab.features.rotas.resources;

import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RecursosDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RotaGravadaDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.RotaRequestDto;
import br.gov.mt.pjc.apisixlab.features.rotas.dtos.ServicoRequestDto;
import br.gov.mt.pjc.apisixlab.features.rotas.services.RotasService;
import br.gov.mt.pjc.apisixlab.shared.constants.Padroes;
import br.gov.mt.pjc.apisixlab.shared.dtos.RemocaoDto;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import tools.jackson.databind.JsonNode;

@Path("/rotas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Rotas", description = "Módulo 2: rotas, serviços e upstreams pela Admin API")
public class RotasResource {

    @Inject
    RotasService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Rotas, upstreams e serviços (curl -s -H \"X-API-KEY: $APISIX_ADMIN_KEY\" http://localhost:39180/apisix/admin/routes)")
    public ResultadoDto<RecursosDto> listar() {
        return registro.resultado(service.listar());
    }

    @PUT
    @Path("/{id}")
    @Operation(summary = "Criar ou trocar a rota (PUT /apisix/admin/routes/{id}) e ler a chave no etcd")
    public ResultadoDto<RotaGravadaDto> gravar(@PathParam("id") @Pattern(regexp = Padroes.ID_LAB, message = Padroes.MENSAGEM_ID_LAB) String id,
                                               @Valid @NotNull(message = "Envie a rota") RotaRequestDto pedido) {
        return registro.resultado(service.gravar(id, pedido));
    }

    @DELETE
    @Path("/{id}")
    @Operation(summary = "Apagar a rota (DELETE /apisix/admin/routes/{id})")
    public ResultadoDto<RemocaoDto> apagar(@PathParam("id") @Pattern(regexp = Padroes.ID_LAB, message = Padroes.MENSAGEM_ID_LAB) String id) {
        return registro.resultado(service.apagar(id));
    }

    @PUT
    @Path("/servicos/{id}")
    @Operation(summary = "Criar ou trocar o serviço (PUT /apisix/admin/services/{id})")
    public ResultadoDto<JsonNode> gravarServico(@PathParam("id") @Pattern(regexp = Padroes.ID_LAB, message = Padroes.MENSAGEM_ID_LAB) String id,
                                                @Valid @NotNull(message = "Envie o serviço") ServicoRequestDto pedido) {
        return registro.resultado(service.gravarServico(id, pedido));
    }

    @DELETE
    @Path("/servicos/{id}")
    @Operation(summary = "Apagar o serviço (DELETE /apisix/admin/services/{id})")
    public ResultadoDto<RemocaoDto> apagarServico(@PathParam("id") @Pattern(regexp = Padroes.ID_LAB, message = Padroes.MENSAGEM_ID_LAB) String id) {
        return registro.resultado(service.apagarServico(id));
    }
}
