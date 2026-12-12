package com.example.demo

import io.vertx.core.http.HttpServer
import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.kotlin.core.http.httpServerOptionsOf
import io.vertx.kotlin.core.json.json
import io.vertx.kotlin.core.json.obj
import io.vertx.kotlin.coroutines.CoroutineRouterSupport
import io.vertx.kotlin.coroutines.CoroutineVerticle
import io.vertx.kotlin.coroutines.coAwait
import io.vertx.pgclient.PgBuilder
import io.vertx.sqlclient.Pool
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.logging.Level
import java.util.logging.LogManager
import java.util.logging.Logger

class MainVerticle : CoroutineVerticle(), CoroutineRouterSupport {
    companion object {
        private val LOGGER = Logger.getLogger(MainVerticle::class.java.name)

        @Throws(IOException::class)
        private fun setupLogging() {
            MainVerticle::class.java.getResourceAsStream("/logging.properties")
                .use { f -> LogManager.getLogManager().readConfiguration(f) }
        }
    }

    private var server: HttpServer? = null

    override suspend fun start() {
        LOGGER.log(Level.INFO, "Starting HTTP server...")

        val appConfig = AppConfig.from(config)
        val pgPool = pgPool(appConfig)
        val postRepository = PostRepository(pgPool)
        val postHandlers = PostsHandler(postRepository)
        val initializer = DataInitializer(pgPool)

        initializer.init()

        val router = routes(postHandlers)

        val options = httpServerOptionsOf(idleTimeout = 5, idleTimeoutUnit = TimeUnit.MINUTES, logActivity = true)
        server = vertx.createHttpServer(options)
            .requestHandler(router)
            .listen(appConfig.httpPort)
            .coAwait()
        LOGGER.log(Level.INFO, "HTTP server started on port ${server?.actualPort()}")
    }

    fun actualPort(): Int = server?.actualPort() ?: -1

    override suspend fun stop() {
        super.stop()
    }

    private suspend fun routes(handlers: PostsHandler): Router {
        val router = Router.router(vertx)

        router.get("/posts")
            .produces("application/json")
            .coHandler {
                handlers.all(it)
            }

        router.post("/posts")
            .consumes("application/json")
            .handler(BodyHandler.create())
            .coHandler {
                handlers.save(it)
            }

        router.get("/posts/:id")
            .produces("application/json")
            .coHandler {
                handlers.getById(it)
            }

        router.put("/posts/:id")
            .consumes("application/json")
            .handler(BodyHandler.create())
            .coHandler {
                handlers.update(it)
            }

        router.delete("/posts/:id")
            .coHandler {
                handlers.delete(it)
            }

        router.route().coFailureHandler {
            if (it.failure() is PostNotFoundException) {
                it.response()
                    .setStatusCode(404)
                    .end(
                        json {
                            obj(
                                "message" to "${it.failure()?.message}",
                                "code" to "not_found"
                            )
                        }.toString()
                    )
            }
        }

        router.get("/hello").coRespond { it.end("Hello from my route") }

        return router
    }

    private fun pgPool(appConfig: AppConfig): Pool =
        PgBuilder.pool()
            .with(appConfig.poolOptions())
            .connectingTo(appConfig.pgConnectOptions())
            .using(vertx)
            .build()
}