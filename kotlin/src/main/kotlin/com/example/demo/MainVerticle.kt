package com.example.demo

import io.vertx.core.Future
import io.vertx.core.VerticleBase
import io.vertx.core.http.HttpServer
import io.vertx.ext.web.Router
import io.vertx.ext.web.handler.BodyHandler
import io.vertx.pgclient.PgBuilder
import io.vertx.sqlclient.Pool
import java.io.IOException
import java.util.logging.Level
import java.util.logging.LogManager
import java.util.logging.Logger

class MainVerticle : VerticleBase() {
    companion object {
        private val LOGGER = Logger.getLogger(MainVerticle::class.java.name)

        @Throws(IOException::class)
        private fun setupLogging() {
            MainVerticle::class.java.getResourceAsStream("/logging.properties")
                .use { f -> LogManager.getLogManager().readConfiguration(f) }
        }
    }

    private var server: HttpServer? = null

    @Throws(Exception::class)
    override fun start(): Future<*> {
        LOGGER.log(Level.INFO, "Starting HTTP server...")

        val appConfig = AppConfig.from(config())
        val pgPool = pgPool(appConfig)
        val postRepository = PostRepository(pgPool)
        val postHandlers = PostsHandler(postRepository)
        val initializer = DataInitializer(pgPool)
        val router = routes(postHandlers)

        return initializer.init()
            .compose {
                vertx.createHttpServer()
                    .requestHandler(router)
                    .listen(appConfig.httpPort)
                    .onSuccess {
                        server = it
                        LOGGER.log(Level.INFO, "HTTP server started on port " + it.actualPort())
                    }
                    .onFailure {
                        LOGGER.log(Level.SEVERE, "Failed to start HTTP server:" + (it.message ?: "unknown"))
                    }
            }
    }

    fun actualPort(): Int = server?.actualPort() ?: -1

    private fun routes(handlers: PostsHandler): Router {
        val router = Router.router(vertx)
        router.get("/posts")
            .produces("application/json")
            .handler { handlers.all(it) }

        router.post("/posts")
            .consumes("application/json")
            .handler(BodyHandler.create())
            .handler { handlers.save(it) }

        router.get("/posts/:id")
            .produces("application/json")
            .handler { handlers.getById(it) }
            .failureHandler {
                val error = it.failure()
                if (error is PostNotFoundException) {
                    it.response().setStatusCode(404).end(error.message)
                }
            }

        router.put("/posts/:id")
            .consumes("application/json")
            .handler(BodyHandler.create())
            .handler { handlers.update(it) }

        router.delete("/posts/:id")
            .handler { handlers.delete(it) }

        router.get("/hello").handler { it.response().end("Hello from my route") }

        return router
    }

    private fun pgPool(appConfig: AppConfig): Pool =
        PgBuilder.pool()
            .with(appConfig.poolOptions())
            .connectingTo(appConfig.pgConnectOptions())
            .using(vertx)
            .build()
}