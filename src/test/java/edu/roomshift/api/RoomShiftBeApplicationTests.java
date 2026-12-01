package edu.roomshift.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "TESTCONTAINERS_ENABLED", matches = "true")
class RoomShiftBeApplicationTests {

	@Test
	void contextLoads() {
	}

}
