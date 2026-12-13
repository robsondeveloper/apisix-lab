package br.gov.mt.pjc.apisixlab.features.metricas.resources;

import br.gov.mt.pjc.apisixlab.features.metricas.dtos.LoggerDto;
import br.gov.mt.pjc.apisixlab.features.metricas.dtos.LoggerRequestDto;
import br.gov.mt.pjc.apisixlab.features.metricas.dtos.MetricasDto;
import br.gov.mt.pjc.apisixlab.features.metricas.services.MetricasService;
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

@Path("/metricas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Observabilidade", description = "Módulo 10: métricas Prometheus e logs (http-logger)")
public class MetricasResource {

    @Inject
    MetricasService service;

    @Inject
    RegistroChamadas registro;

    @GET
    @Operation(summary = "Métricas do APISIX (curl -s http://localhost:29091/apisix/prometheus/metrics)")
    public ResultadoDto<MetricasDto> metricas() {
        return registro.resultado(service.metricas());
    }

    @GET
    @Path("/logger")
    @Operation(summary = "Global rule lab-logs (http-logger)")
    public ResultadoDto<LoggerDto> logger() {
        return registro.resultado(service.logger());
    }

    @PUT
    @Path("/logger")
    @Operation(summary = "Ligar ou desligar o http-logger (PUT/DELETE /apisix/admin/global_rules/lab-logs)")
    public ResultadoDto<LoggerDto> configurarLogger(@Valid @NotNull(message = "Envie a configuração") LoggerRequestDto pedido) {
        return registro.resultado(service.configurarLogger(pedido));
    }
}
