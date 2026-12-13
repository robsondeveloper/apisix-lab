package br.gov.mt.pjc.apisixlab.features.opa.resources;

import br.gov.mt.pjc.apisixlab.features.opa.dtos.EstadoOpaDto;
import br.gov.mt.pjc.apisixlab.features.opa.dtos.PoliticaRequestDto;
import br.gov.mt.pjc.apisixlab.features.opa.dtos.TesteOpaDto;
import br.gov.mt.pjc.apisixlab.features.opa.dtos.TesteOpaRequestDto;
import br.gov.mt.pjc.apisixlab.features.opa.services.OpaGatewayService;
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

@Path("/opa")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "OPA", description = "Módulo 7: autorização na borda com o plugin opa e a política lab-gateway")
public class OpaGatewayResource {

    @Inject
    OpaGatewayService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Política lab-gateway e plugins da rota lab-opa")
    public ResultadoDto<EstadoOpaDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Path("/politica")
    @Operation(summary = "Trocar a política (PUT /v1/policies/lab-gateway no OPA), sem mexer no APISIX")
    public ResultadoDto<EstadoOpaDto> gravar(@Valid @NotNull(message = "Envie a política") PoliticaRequestDto pedido) {
        return registro.resultado(service.gravar(pedido.rego()));
    }

    @POST
    @Path("/politica/restaurar")
    @Operation(summary = "Voltar a política original do lab")
    public ResultadoDto<EstadoOpaDto> restaurar() {
        return registro.resultado(service.gravar(service.politicaOriginal()));
    }

    @POST
    @Path("/testar")
    @Operation(summary = "Input reconstruído + decisão do OPA + a mesma requisição pelo gateway com o token da persona")
    public ResultadoDto<TesteOpaDto> testar(@Valid @NotNull(message = "Envie o teste") TesteOpaRequestDto pedido) {
        return registro.resultado(service.testar(pedido.usuario(), pedido.metodo(), pedido.caminho()));
    }
}
