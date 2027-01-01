package com.kaucjuszGo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KaucjuszGoApplicationTests extends IntegrationTest {

	@Test
	void contextLoadsAndAllMigrationsAreApplied() {
		Integer failed = jdbc.queryForObject(
				"SELECT count(*) FROM flyway_schema_history WHERE NOT success", Integer.class);
		assertEquals(0, failed);
	}

}
