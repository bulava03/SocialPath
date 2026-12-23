package com.socialpath;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.junit.jupiter.api.Test;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Boots the full application context against a real MySQL started by
 * Testcontainers, which also exercises the Flyway migration end to end.
 * Requires a Docker daemon (present locally and on the CI runner).
 */
@SpringBootTest
class SocialPathApplicationTests {

	@ServiceConnection
	static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

	static {
		// Stays until the JVM exits, as the application does: its background tasks need it.
		MYSQL.start();
	}

	@Test
	void contextLoads() {
	}

}
