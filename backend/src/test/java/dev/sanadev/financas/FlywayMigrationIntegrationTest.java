package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class FlywayMigrationIntegrationTest {

    @Autowired Flyway flyway;

    @Test
    void shouldApplyVersionedSchemaBeforeHibernateValidation() {
        var current = flyway.info().current();
        assertNotNull(current);
        assertEquals("2", current.getVersion().getVersion());
    }
}
