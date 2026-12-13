package br.gov.mt.pjc.apisixlab.features.sistema.resources;

import br.gov.mt.pjc.apisixlab.features.sistema.dtos.CredenciaisDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.SaudeDto;
import br.gov.mt.pjc.apisixlab.features.sistema.dtos.StatusDto;
import br.gov.mt.pjc.apisixlab.features.sistema.services.SistemaService;
import br.gov.mt.pjc.apisixlab.shared.dtos.ResultadoDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/sistema")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
@Tag(name = "Sistema", description = "Estado do APISIX e do etcd, preparação do lab e credenciais de estudo")
public class SistemaResource {

    @Inject
    SistemaService service;

    @GET
    @Path("/saude")
    @Operation(summary = "Estado resumido do APISIX; nunca falha")
    public ResultadoDto<SaudeDto> saude() {
        return service.saude();
    }

    @GET
    @Path("/status")
    @Operation(summary = "Versão, contagens da Admin API, chaves no etcd e dependências")
    public ResultadoDto<StatusDto> status() {
        return service.status();
    }

    @POST
    @Path("/preparar")
    @Operation(summary = "Criar (de forma idempotente) upstreams, rotas, consumers, realm do Keycloak e política do OPA")
    public ResultadoDto<PreparacaoDto> preparar() {
        return service.preparar();
    }

    @POST
    @Path("/recriar")
    @Operation(summary = "Apagar só o que é do lab (ids lab-* e teste-*, realm lab) e preparar de novo")
    public ResultadoDto<PreparacaoDto> recriar() {
        return service.recriar();
    }

    @GET
    @Path("/credenciais")
    @Operation(summary = "Endereços, admin key, personas, consumers e comandos de CLI prontos para copiar")
    public ResultadoDto<CredenciaisDto> credenciais() {
        return service.credenciais();
    }
}
