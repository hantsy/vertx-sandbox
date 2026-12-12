package com.example.demo;

import io.vertx.core.DeploymentOptions;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClientOptions;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonObject;
import io.vertx.core.spi.VerticleFactory;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import jakarta.inject.Inject;
import org.jboss.weld.junit5.EnableWeld;
import org.jboss.weld.junit5.ExplicitParamInjection;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@EnableWeld
@ExplicitParamInjection
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(VertxExtension.class)
public class TestMainVerticle {
    private static final Logger LOGGER = Logger.getLogger(TestMainVerticle.class.getName());

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("blogdb")
        .withUsername("user")
        .withPassword("password")
        .withInitScript("init.sql");

    static {
        // Weld creates the PgPool before @BeforeAll; start early so db.* props are available.
        postgres.start();
        System.setProperty("db.host", postgres.getHost());
        System.setProperty("db.port", Integer.toString(postgres.getMappedPort(5432)));
        System.setProperty("db.database", postgres.getDatabaseName());
        System.setProperty("db.user", postgres.getUsername());
        System.setProperty("db.password", postgres.getPassword());
    }

    @WeldSetup
    static final WeldInitiator weld = WeldInitiator.from(
            WeldInitiator.createWeld().addPackage(false, DemoApplication.class)
        )
        .build();

    @Inject
    Vertx vertx;

    @Inject
    VerticleFactory factory;

    int httpPort;

    @BeforeAll
    public void setupAll(VertxTestContext testContext) throws IOException {
        httpPort = freePort();
        var options = new DeploymentOptions().setConfig(
            new JsonObject().put("http.port", httpPort)
        );
        vertx.deployVerticle(factory.prefix() + ":" + MainVerticle.class.getName(), options)
            .onSuccess(id -> {
                LOGGER.info("deployed:" + id);
                testContext.completeNow();
            })
            .onFailure(testContext::failNow);
    }

    @Test
    public void testVertx(VertxTestContext testContext) {
        assertThat(vertx).isNotNull();
        testContext.completeNow();
    }

    @Test
    void testGetAll(VertxTestContext testContext) {
        LOGGER.log(Level.INFO, "running test: {0}", "testGetAll");
        var options = new HttpClientOptions()
            .setDefaultPort(httpPort);
        var client = vertx.createHttpClient(options);

        client.request(HttpMethod.GET, "/posts")
            .flatMap(req -> req.send().flatMap(HttpClientResponse::body))
            .onSuccess(
                buffer -> testContext.verify(
                    () -> {
                        assertThat(buffer.toJsonArray().size()).isEqualTo(2);
                        testContext.completeNow();
                    }
                )
            )
            .onFailure(testContext::failNow);
    }

    private static int freePort() throws IOException {
        try (var socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
