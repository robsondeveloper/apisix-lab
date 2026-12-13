package br.gov.mt.pjc.apisixlab.features.console.resources;

import br.gov.mt.pjc.apisixlab.features.console.dtos.ConsoleRequestDto;
import br.gov.mt.pjc.apisixlab.features.console.dtos.ConsoleRespostaDto;
import br.gov.mt.pjc.apisixlab.features.console.services.ConsoleService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import br.gov.mt.pjc.apisixlab.shared.http.RegistroChamadas;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/console")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Console", description = "Módulo 11: requisição livre à Admin API (escrita só em lab-*/teste-*) ou ao gateway")
public class ConsoleResource {

    @Inject
    ConsoleService service;

    @Inject
    RegistroChamadas registro;

    @POST
    @Operation(summary = "Executar uma requisição livre e devolver a resposta crua")
    public ResultadoDto<ConsoleRespostaDto> executar(@Valid @NotNull(message = "Envie a requisição") ConsoleRequestDto pedido) {
        return registro.resultado(service.executar(pedido));
    }
}
