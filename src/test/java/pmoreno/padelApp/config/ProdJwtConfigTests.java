package pmoreno.padelApp.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

public class ProdJwtConfigTests {

    @Test
    @DisplayName("Should not start in prod without an audience, because Spring would accept tokens for other apps")
    void shouldFail_whenAudienceIsEmpty(){
        assertThrows(IllegalArgumentException.class, () -> new ProdJwtConfig(""));
        assertThrows(IllegalArgumentException.class, () -> new ProdJwtConfig("  "));
        assertDoesNotThrow(() -> new ProdJwtConfig("https://api.padelapp.es"));
    }
}
