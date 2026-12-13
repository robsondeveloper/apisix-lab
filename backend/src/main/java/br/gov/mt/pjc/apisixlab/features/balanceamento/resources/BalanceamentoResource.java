package br.gov.mt.pjc.apisixlab.features.balanceamento.resources;

import br.gov.mt.pjc.apisixlab.features.balanceamento.dtos.BalanceamentoDto;
import br.gov.mt.pjc.apisixlab.features.balanceamento.dtos.BalanceamentoRequestDto;
import br.gov.mt.pjc.apisixlab.features.balanceamento.services.BalanceamentoService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/balanceamento")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Balanceamento", description = "Módulo 3: algoritmos, pesos e health checks do upstream lab-whoami")
public class BalanceamentoResource {

    @Inject
    BalanceamentoService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Upstream lab-whoami e estado dos nós (Control API /v1/healthcheck/upstreams/lab-whoami)")
    public ResultadoDto<BalanceamentoDto> estado() {
        return registro.resultado(service.estado());
    }

    @PUT
    @Operation(summary = "Trocar algoritmo, pesos e health checks (PATCH /apisix/admin/upstreams/lab-whoami)")
    public ResultadoDto<BalanceamentoDto> configurar(@Valid @NotNull(message = "Envie a configuração") BalanceamentoRequestDto pedido) {
        return registro.resultado(service.configurar(pedido));
    }
}
