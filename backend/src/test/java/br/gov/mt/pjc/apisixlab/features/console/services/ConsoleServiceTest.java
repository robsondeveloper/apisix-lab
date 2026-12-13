package br.gov.mt.pjc.apisixlab.features.console.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConsoleServiceTest {

    @Test
    void deveDeixarLerTudo() {
        assertDoesNotThrow(() -> ConsoleService.verificarEscrita("GET", "/apisix/admin/ssls"));
        assertDoesNotThrow(() -> ConsoleService.verificarEscrita("GET", "/apisix/admin/routes/qualquer"));
    }

    @Test
    void deveDeixarEscreverSoEmObjetosDoLab() {
        assertDoesNotThrow(() -> ConsoleService.verificarEscrita("PUT", "/apisix/admin/routes/teste-console"));
        assertDoesNotThrow(() -> ConsoleService.verificarEscrita("DELETE", "/apisix/admin/global_rules/lab-logs"));
        assertThrows(IllegalArgumentException.class, () -> ConsoleService.verificarEscrita("PUT", "/apisix/admin/routes/producao"));
        assertThrows(IllegalArgumentException.class, () -> ConsoleService.verificarEscrita("POST", "/apisix/admin/routes"));
        assertThrows(IllegalArgumentException.class, () -> ConsoleService.verificarEscrita("PUT", "/apisix/admin/ssls/lab-x"));
        assertThrows(IllegalArgumentException.class, () -> ConsoleService.verificarEscrita("PUT", "/apisix/admin/plugin_metadata/http-logger"));
        assertThrows(IllegalArgumentException.class, () -> ConsoleService.verificarEscrita("PATCH", "/outra/coisa"));
    }
}
