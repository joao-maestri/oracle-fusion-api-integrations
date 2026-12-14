package io.github.joaomaestri.fusion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ListarFornecedoresTest {
    FusionFalso fusion;

    @BeforeEach void subir() throws Exception { fusion = new FusionFalso(); }
    @AfterEach void parar() { fusion.parar(); }

    @Test
    void paginacaoPercorreTodasAsPaginas() {
        assertEquals(7, fusion.client().listAll("suppliers", null, null, 3).size());
        assertEquals(List.of("0", "3", "6"), fusion.offsets);
        assertTrue(fusion.ultimoAuth.startsWith("Basic "));
    }

    @Test
    void retryEm503() {
        fusion.falhas.set(2);
        assertEquals(7, fusion.client().listAll("suppliers", null, null, 100).size());
    }

    @Test
    void exigeCredenciais() {
        assertThrows(IllegalArgumentException.class,
                () -> new FusionClient(FusionConfig.basic(fusion.base, null, null)));
    }
}
