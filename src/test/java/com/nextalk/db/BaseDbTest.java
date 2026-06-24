package com.nextalk.db;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
public abstract class BaseDbTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withInitScript("schema.sql");

    protected static DatabaseManager db;

    @BeforeAll
    static void initDb() throws Exception {
        db = new DatabaseManager(
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword(),
                3
        );
    }

    @AfterAll
    static void closeDb() {
        if (db != null) db.close();
    }
}
