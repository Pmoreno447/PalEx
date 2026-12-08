package pmoreno.padelApp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// Sin perfil la app no arranca: se prueba con los mismos que en desarrollo
@SpringBootTest
@ActiveProfiles({"dev", "local"})
class PadelAppApplicationTests {

	@Test
	void contextLoads() {
	}

}
