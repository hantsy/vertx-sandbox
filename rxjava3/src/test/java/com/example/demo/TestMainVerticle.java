package com.example.demo;

import io.vertx.core.DeploymentOptions;
import io.vertx.core.json.JsonObject;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import io.vertx.rxjava3.core.RxHelper;
import io.vertx.rxjava3.core.Vertx;
import io.vertx.rxjava3.ext.web.client.WebClient;
import io.vertx.rxjava3.ext.web.codec.BodyCodec;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(OrderAnnotation.class)
@ExtendWith(VertxExtension.class)
public class TestMainVerticle {
    private static final Logger LOGGER = Logger.getLogger(TestMainVerticle.class.getName());

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("blogdb")
        .withUsername("user")
        .withPassword("password")
        .withInitScript("init.sql");

    WebClient client;
    MainVerticle verticle;

    @BeforeAll
    void setUp(Vertx vertx, VertxTestContext testContext) {
        verticle = new MainVerticle();
        var options = new DeploymentOptions().setConfig(dbConfig());
        RxHelper.deployVerticle(vertx, verticle, options)
            .subscribe(
                id -> testContext.verify(() -> {
                    LOGGER.info("deployed: " + id);
                    this.client = WebClient.create(vertx, new io.vertx.ext.web.client.WebClientOptions()
                        .setDefaultPort(verticle.actualPort()));
                    testContext.completeNow();
                }),
                testContext::failNow
            );
    }

    private JsonObject dbConfig() {
        return new JsonObject()
            .put("http.port", 0)
            .put("db.host", postgres.getHost())
            .put("db.port", postgres.getMappedPort(5432))
            .put("db.database", postgres.getDatabaseName())
            .put("db.user", postgres.getUsername())
            .put("db.password", postgres.getPassword());
    }

    @Test
    @Order(1)
    void testGetAll(VertxTestContext testContext) {
        client.get("/posts")
            .as(BodyCodec.jsonArray())
            .rxSend()
            .subscribe(
                response -> testContext.verify(() -> {
                    assertThat(response.body().size()).isEqualTo(2);
                    testContext.completeNow();
                }),
                testContext::failNow
            );
    }

    @Test
    @Order(2)
    void testHello(VertxTestContext testContext) {
        client.get("/hello")
            .as(BodyCodec.string())
            .rxSend()
            .subscribe(
                response -> testContext.verify(() -> {
                    assertThat(response.body()).contains("Hello");
                    testContext.completeNow();
                }),
                testContext::failNow
            );
    }

    @Test
    @Order(3)
    void testCreatPost(VertxTestContext testContext) {
        client.post("/posts")
            .putHeader("Content-Type", "application/json")
            .rxSendJson(new CreatePostCommand(
                "The quick brown fox jumps over the lazy dog",
                "body of the quick brown fox jumps over the lazy dog"
            ))
            .subscribe(
                response -> testContext.verify(() -> {
                    assertThat(response.statusCode()).isEqualTo(201);
                    assertThat(response.getHeader("Location")).isNotNull();
                    testContext.completeNow();
                }),
                testContext::failNow
            );
    }

}