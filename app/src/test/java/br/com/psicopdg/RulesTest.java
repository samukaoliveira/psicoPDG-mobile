package br.com.psicopdg;

import static org.junit.Assert.*;

import org.junit.Test;

public class RulesTest {

    @Test
    public void prices() {
        assertEquals(9000, Rules.price("ANAMNESE", "PIX"));
        assertEquals(8000, Rules.price("INDIVIDUAL", "CARTAO"));
        assertEquals(30000, Rules.price("PACOTE", "DINHEIRO"));
        assertEquals(30000, Rules.price("PACOTE", "PIX"));
        assertEquals(31500, Rules.price("PACOTE", "CARTAO"));
    }

    @Test
    public void dates() {
        assertEquals("18/12/2026", Rules.date("2026-12-18T14:00:00"));
    }

    @Test
    public void origin() throws Exception {
        assertEquals("https://example.org", Api.validate("https://example.org/"));
        assertThrows(java.io.IOException.class, () -> Api.validate("http://example.org"));
        assertThrows(java.io.IOException.class, () -> Api.validate("https://example.org/api"));
    }
}
