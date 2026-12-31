package com.example.nersentinel;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"spring.profiles.active=test", "spring.datasource.url=jdbc:h2:mem:context-test;DB_CLOSE_DELAY=-1"})
class DemoApplicationTests {

	@Test
	void contextLoads() {
	}

}
