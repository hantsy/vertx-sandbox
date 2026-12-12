package com.example.demo;

import io.vertx.core.DeploymentOptions;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.Json;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.HttpResponse;
import io.vertx.ext.web.client.WebClient;
import io.vertx.ext.web.client.WebClientOptions;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(VertxExtension.class)
@Slf4j
public class TestMainVerticleWithWebClient {

    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
        .withDatabaseName("blogdb")
        .withUsername("user")
        .withPassword("password")
        .withInitScript("init.sql");

    WebClient client;
    MainVerticle verticle;

    @BeforeAll
    void setup(Vertx vertx, VertxTestContext testContext) {
        verticle = new MainVerticle();
        var options = new DeploymentOptions().setConfig(dbConfig());
        vertx.deployVerticle(verticle, options)
            .onComplete(testContext.succeeding(id -> {
                log.debug("Deployed: {}", id);
                var clientOptions = new WebClientOptions()
                    .setDefaultPort(verticle.actualPort());
                client = WebClient.create(vertx, clientOptions);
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
    void getAllPosts(Vertx vertx, VertxTestContext testContext) {
        var query = """
            query {
                allPosts{
                    id
                    title
                    content
                }
            }""";
        client.post("/graphql")
            .sendJson(Map.of("query", query))
            .map(HttpResponse::body)
            .onSuccess((Buffer buffer) -> {
                    log.info("buf: {}", buffer.toString());
                    JsonArray array = buffer.toJsonObject()
                        .getJsonObject("data")
                        .getJsonArray("allPosts");
                    assertThat(array.size()).isGreaterThan(0);

                    var titles = array.getList().stream().map(o -> ((Map<String, Object>) o).get("title")).toList();
                    assertThat(titles).anyMatch(s -> ((String) s).startsWith("HELLO"));
                    testContext.completeNow();
                }
            );
    }

    @Test
    void createPost(Vertx vertx, VertxTestContext testContext) {
        String TITLE = "My post created by Vertx HttpClient";
        var creatPostQuery = """
            mutation newPost($input:CreatePostInput!){
                createPost(createPostInput:$input)
            }""";
        client.post("/graphql")
            .sendJson(Map.of(
                    "query", creatPostQuery,
                    "variables", Map.of(
                        "input", Map.of(
                            "title", TITLE,
                            "content", "content of my post"
                        )
                    )
                )
            )
            .map(HttpResponse::body)
            .flatMap(buf -> {
                log.debug("create post buf: {}", buf.toString());
                Object id = buf.toJsonObject().getJsonObject("data").getValue("createPost");

                log.info("created post: {}", id);
                assertThat(id).isNotNull();

                var postById = """
                    query post($id:String!) {
                        postById(postId:$id){id title content}
                    }""";

                return client.post("/graphql")
                    .sendJson(Map.of(
                            "query", postById,
                            "variables", Map.of("id", id.toString())
                        )
                    )
                    .map(HttpResponse::body);
            })
            .onComplete(
                testContext.succeeding(
                    buffer -> testContext.verify(
                        () -> {
                            log.info("buf: {}", buffer.toString());
                            String title = buffer.toJsonObject()
                                .getJsonObject("data")
                                .getJsonObject("postById")
                                .getString("title");
                            assertThat(title).isEqualTo(TITLE.toUpperCase());
                            testContext.completeNow();
                        }
                    )
                )
            );
    }

    //@Test
    public void testFileUpload(Vertx vertx, VertxTestContext testContext) throws Exception {
        Buffer fileBuf = vertx.fileSystem().readFileBlocking("test.txt");
        var form = io.vertx.ext.web.multipart.MultipartForm.create();
        String query = """
            mutation upload($file:Upload!){
                upload(file:$file)
            }
            """;
        var variables = new HashMap<String, Object>();
        variables.put("file", null);
        form.attribute("operations", Json.encode(Map.of("query", query, "variables", variables)));
        form.attribute("map", Json.encode(Map.of("file0", List.of("variables.file"))));
        form.textFileUpload("file0", "test.txt", fileBuf, "text/plain");

        client.post("/graphql")
            .sendMultipartForm(form)
            .onSuccess(
                data -> log.info("data of upload: {}", data.bodyAsString())
            )
            .onFailure(e -> log.error("error: {}", e));
    }
}