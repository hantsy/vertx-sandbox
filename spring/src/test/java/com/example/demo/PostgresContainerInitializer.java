package com.example.demo;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.postgresql.PostgreSQLContainer;

public class PostgresContainerInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("blogdb")
        .withUsername("user")
        .withPassword("password")
        .withInitScript("init.sql");

    static {
        postgres.start();
    }

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(
            applicationContext,
            "http.port=0",
            "db.host=" + postgres.getHost(),
            "db.port=" + postgres.getMappedPort(5432),
            "db.database=" + postgres.getDatabaseName(),
            "db.user=" + postgres.getUsername(),
            "db.password=" + postgres.getPassword()
        );
    }
}
