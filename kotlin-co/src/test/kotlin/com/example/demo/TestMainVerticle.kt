package com.example.demo

import io.kotest.matchers.equals.shouldBeEqual
import io.vertx.core.DeploymentOptions
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.ext.web.client.WebClient
import io.vertx.ext.web.client.WebClientOptions
import io.vertx.kotlin.coroutines.coAwait
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import tools.jackson.module.kotlin.jacksonTypeRef
import java.util.*
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.time.Duration.Companion.milliseconds

@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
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

    lateinit var vertx: Vertx
    lateinit var client: WebClient
    lateinit var mainVerticle: MainVerticle

    @BeforeAll
    fun setUp() = runTest {
        vertx = Vertx.vertx()
        mainVerticle = MainVerticle()
        val options = DeploymentOptions().setConfig(
            JsonObject()
                .put("http.port", 0)
                .put("db.host", postgres.host)
                .put("db.port", postgres.getMappedPort(5432))
                .put("db.database", postgres.databaseName)
                .put("db.user", postgres.username)
                .put("db.password", postgres.password)
        )
        vertx.deployVerticle(mainVerticle, options).coAwait()
        client = WebClient.create(
            vertx,
            WebClientOptions().setDefaultPort(mainVerticle.actualPort())
        )
        LOGGER.log(Level.INFO, "Deployed MainVerticle on port ${mainVerticle.actualPort()}")
    }

    @AfterAll
    fun tearDown() {
        vertx.close()
    }

    @Test
    fun `get all posts`() = runTest {
        val response = client.get("/posts").send().coAwait()
        response.statusCode() shouldBeEqual 200
        val posts: List<Post> = KotlinJsonFactory.MAPPER.readValue(response.bodyAsString(), jacksonTypeRef<List<Post>>())
        posts.size shouldBeEqual 2
    }

    @Test
    fun `get post by none-existing id`() = runTest(timeout = 500.milliseconds) {
        val id = UUID.randomUUID()
        val response = client.get("/posts/$id").send().coAwait()
        response.statusCode() shouldBeEqual 404
    }
}
