package com.example.demo;

import io.vertx.core.DeploymentOptions;
import io.vertx.core.Vertx;
import io.vertx.core.http.WebSocketClient;
import io.vertx.core.http.WebSocketClientOptions;
import io.vertx.core.http.WebSocketConnectOptions;
import io.vertx.core.json.JsonObject;
import io.vertx.junit5.VertxExtension;
import io.vertx.junit5.VertxTestContext;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(VertxExtension.class)
@Slf4j
public class TestMainVerticle {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("blogdb")
        .withUsername("user")
        .withPassword("password")
        .withInitScript("init.sql");

    WebSocketClient client;
    MainVerticle verticle;

    @BeforeAll
    void setup(Vertx vertx, VertxTestContext testContext) {
        verticle = new MainVerticle();
        var options = new DeploymentOptions().setConfig(dbConfig());
        vertx.deployVerticle(verticle, options)
            .onComplete(testContext.succeeding(id -> {
                log.debug("Deployed: {}", id);
                var wsOptions = new WebSocketClientOptions()
                    .setConnectTimeout(7200)
                    .setDefaultPort(verticle.actualPort());
                client = vertx.createWebSocketClient(wsOptions);
                testContext.completeNow();
            }));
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
    public void testCreatePost(VertxTestContext testContext) throws InterruptedException {
        var createdPostReplay = new ArrayList<String>();
        CountDownLatch latch = new CountDownLatch(1);
        var connectOptions = new WebSocketConnectOptions()
            .addSubProtocol("graphql-transport-ws")
            .setURI("/graphql");
        client.connect(connectOptions)
            .onSuccess(socket -> {

                socket.closeHandler(v -> log.info("websocket is being closed"));
                socket.endHandler(v -> log.info("websocket is being ended"));
                socket.exceptionHandler(e -> log.info("catching websocket exception: {}", e.getMessage()));

                socket.textMessageHandler(text -> {
                    log.info("handling websocket message: {}", text);
                    JsonObject obj = new JsonObject(text);
                    String type = obj.getString("type");
                    if (type.equals("connection_ack")) {
                        return;
                    } else if (type.equals("next")) {
                        var id = obj.getJsonObject("payload").getJsonObject("data").getString("createPost");
                        log.info("created post id: {}", id);
                        createdPostReplay.add(id);
                    }
                    latch.countDown();
                });

                JsonObject messageInit = new JsonObject()
                    .put("type", "connection_init")
                    .put("id", "1");
                JsonObject createPostData = new JsonObject()
                    .put("payload", new JsonObject()
                        .put("query", "mutation newPost($input:CreatePostInput!){ createPost(createPostInput:$input)}")
                        .put("variables", new JsonObject()
                            .put(
                                "input", new JsonObject()
                                    .put("title", "test title")
                                    .put("content", "content of the new post")
                            )
                        )
                    )
                    .put("type", "subscribe")
                    .put("id", "1");
                socket.write(messageInit.toBuffer());
                socket.write(createPostData.toBuffer());

                testContext.completeNow();
            })
            .onFailure(e -> {
                log.error("error:" + e);
                testContext.failNow(e);
            });

        latch.await(5000, TimeUnit.MILLISECONDS);
        assertThat(createdPostReplay).hasSize(1);
        assertThat(createdPostReplay.getFirst()).isNotNull();
    }
}