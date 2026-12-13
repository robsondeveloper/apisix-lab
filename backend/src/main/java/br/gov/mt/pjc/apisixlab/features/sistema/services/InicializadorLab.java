package br.gov.mt.pjc.apisixlab.features.sistema.services;

import br.gov.mt.pjc.apisixlab.features.sistema.dtos.PreparacaoDto;
import br.gov.mt.pjc.apisixlab.features.sistema.enums.SituacaoPassoEnum;
import br.gov.mt.pjc.apisixlab.shared.apisix.AdminClient;
import br.gov.mt.pjc.apisixlab.shared.keycloak.KeycloakClient;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

/**
 * Na subida, numa thread separada: espera a Admin API e o Keycloak responderem e roda o preparar com
 * retentativa e backoff. O backend fica UP sem esperar por isso.
 */
@ApplicationScoped
public class InicializadorLab {

    private static final Logger LOG = Logger.getLogger(InicializadorLab.class);
    private static final int TENTATIVAS = 60;

    @ConfigProperty(name = "lab.inicializar")
    boolean inicializar;

    @Inject
    AdminClient admin;

    @Inject
    KeycloakClient keycloak;

    @Inject
    PreparacaoService preparacao;

    private volatile Thread tarefa;

    void aoIniciar(@Observes StartupEvent evento) {
        if (!inicializar) {
            LOG.info("lab.inicializar=false: o lab não será preparado automaticamente");
            return;
        }
        tarefa = Thread.ofVirtual().name("preparar-lab").start(this::prepararQuandoPronto);
    }

    void aoParar(@Observes ShutdownEvent evento) {
        if (tarefa != null) {
            tarefa.interrupt();
        }
    }

    private void prepararQuandoPronto() {
        for (int tentativa = 1; tentativa <= TENTATIVAS && !Thread.currentThread().isInterrupted(); tentativa++) {
            if (admin.responde(AdminClient.BASE + "/routes") && keycloak.responde("/realms/master")) {
                try {
                    PreparacaoDto resultado = preparacao.preparar();
                    long mudados = resultado.passos().stream()
                            .filter(passo -> !SituacaoPassoEnum.JA_EXISTIA.name().equals(passo.situacao())).count();
                    LOG.infof("Lab preparado: %d passos verificados, %d criados ou atualizados", resultado.passos().size(), mudados);
                    return;
                } catch (RuntimeException e) {
                    LOG.warnf("Preparação do lab falhou (tentativa %d de %d): %s", tentativa, TENTATIVAS, e.getMessage());
                }
            } else {
                LOG.infof("Aguardando a Admin API em %s e o Keycloak em %s (tentativa %d de %d)", admin.url(), keycloak.url(),
                        tentativa, TENTATIVAS);
            }
            try {
                Thread.sleep(Math.min(1000L * tentativa, 5000L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        LOG.warn("O lab não foi preparado automaticamente. Use Preparar na tela Início.");
    }
}
