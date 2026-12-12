package com.example.demo

import io.vertx.core.DeploymentOptions
import io.vertx.core.Vertx
import io.vertx.core.buffer.Buffer
import io.vertx.core.http.HttpClient
import io.vertx.core.http.HttpClientOptions
import io.vertx.core.http.HttpClientResponse
import io.vertx.core.http.HttpMethod
import io.vertx.core.json.JsonObject
import io.vertx.junit5.Timeout
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.*
import org.junit.jupiter.api.extension.ExtendWith
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.*
import java.util.concurrent.TimeUnit
import java.util.logging.Level
import java.util.logging.Logger

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith(VertxExtension::class)
class TestMainVerticle {
    companion object {
        private val LOGGER = Logger.getLogger(TestMainVerticle::class.java.name)

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("blogdb")
            .withUsername("user")
            .withPassword("password")
            .withInitScript("init.sql")
    }

    lateinit var client: HttpClient
    lateinit var verticle: MainVerticle

    @BeforeAll
    fun setup(vertx: Vertx, testContext: VertxTestContext) {
        verticle = MainVerticle()
        val options = DeploymentOptions().setConfig(dbConfig())
        vertx.deployVerticle(verticle, options)
            .onComplete(
                testContext.succeeding { id: String? ->
                    LOGGER.log(Level.INFO, "deployed:{0}", arrayOf(id))
                    val clientOptions = HttpClientOptions()
                        .setDefaultPort(verticle.actualPort())
                    this.client = vertx.createHttpClient(clientOptions)
                    testContext.completeNow()
                }
            )
    }

    private fun dbConfig(): JsonObject =
        JsonObject()
            .put("http.port", 0)
            .put("db.host", postgres.host)
            .put("db.port", postgres.getMappedPort(5432))
            .put("db.database", postgres.databaseName)
            .put("db.user", postgres.username)
            .put("db.password", postgres.password)

    @AfterEach
    @DisplayName("Check that the verticle is still there")
    fun lastChecks(vertx: Vertx) {
        assertThat(vertx.deploymentIDs())
            .isNotEmpty()
            .hasSize(1)
    }

    @RepeatedTest(3)
    @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
    @DisplayName("Check the HTTP response...")
    fun testHello(vertx: Vertx, testContext: VertxTestContext) {
        client.request(HttpMethod.GET, "/hello")
            .flatMap { it.send() }
            .flatMap { it.body() }
            .onComplete(
                testContext.succeeding { buffer: Buffer ->
                    testContext.verify {
                        assertThat(buffer.toString()).contains("Hello")
                        testContext.completeNow()
                    }
                }
            )
    }

    @Test
    fun `get all posts`(vertx: Vertx, testContext: VertxTestContext) {
        client.request(HttpMethod.GET, "/posts")
            .flatMap { it.send() }
            .flatMap { it.body() }
            .onComplete(
                testContext.succeeding { buffer: Buffer ->
                    testContext.verify {
                        assertThat(buffer.toJsonArray().size()).isEqualTo(2)
                        testContext.completeNow()
                    }
                }
            )
    }

    @Test
    fun `get post by non-existing id`(vertx: Vertx, testContext: VertxTestContext) {
        val postByIdUrl = "/posts/" + UUID.randomUUID()
        client.request(HttpMethod.GET, postByIdUrl)
            .flatMap { it.send() }
            .onComplete(
                testContext.succeeding { response: HttpClientResponse ->
                    testContext.verify {
                        assertThat(response.statusCode()).isEqualTo(404)
                        testContext.completeNow()
                    }
                }
            )
    }
}
