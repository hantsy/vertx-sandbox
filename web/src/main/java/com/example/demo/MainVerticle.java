package com.example.demo;

import io.vertx.core.Future;
import io.vertx.core.MultiMap;
import io.vertx.core.VerticleBase;
import io.vertx.core.http.HttpServer;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.BodyHandler;
import io.vertx.pgclient.PgBuilder;
import io.vertx.sqlclient.Pool;

import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;

public class MainVerticle extends VerticleBase {

    private final static Logger LOGGER = Logger.getLogger(MainVerticle.class.getName());

    private HttpServer server;

    @Override
    public Future<?> start() throws Exception {
        LOGGER.log(Level.INFO, "Starting HTTP server...");
        //setupLogging();

        var appConfig = AppConfig.from(config());

        //Create a PgPool instance
        var pgPool = pgPool(appConfig);

        //Creating PostRepository
        var postRepository = PostRepository.create(pgPool);

        //Creating PostHandler
        var postHandlers = PostsHandler.create(postRepository);

        // Initializing the sample data
        var initializer = DataInitializer.create(pgPool);

        // Configure routes
        var router = routes(postHandlers);

        // Create the HTTP server
        return initializer.init()
            .compose(v -> vertx.createHttpServer()
                // Handle every request using the router
                .requestHandler(router)
                // Start listening
                .listen(appConfig.httpPort())
                // Print the port
                .onSuccess(s -> {
                    this.server = s;
                    LOGGER.log(Level.INFO, "HTTP server started on port:" + s.actualPort());
                })
                .onFailure(event -> LOGGER.log(Level.INFO, "Failed to start HTTP server:" + event.getMessage()))
            );
    }

    public int actualPort() {
        return server == null ? -1 : server.actualPort();
    }

    @Override
    public Future<?> stop() throws Exception {
        return super.stop();
    }

    //create routes
    private Router routes(PostsHandler handlers) {

        // Create a Router
        Router router = Router.router(vertx);
        // register BodyHandler globally.
        //router.route().handler(BodyHandler.create());
        router.get("/posts").produces("application/json").handler(handlers::all);
        router.post("/posts").consumes("application/json").handler(BodyHandler.create()).handler(handlers::save);
        router.get("/posts/:id").produces("application/json").handler(handlers::get)
            .failureHandler(frc -> {
                Throwable failure = frc.failure();
                if (failure instanceof PostNotFoundException) {
                    frc.response().setStatusCode(404).end();
                }
                frc.response().setStatusCode(500).setStatusMessage("Server internal error:" + failure.getMessage()).end();
            });
        router.put("/posts/:id").consumes("application/json").handler(BodyHandler.create()).handler(handlers::update);
        router.delete("/posts/:id").handler(handlers::delete);

        // Mount the handler for all incoming requests at every path and HTTP method
        router.get("/hello").handler(context -> {
            // Get the address of the request
            String address = context.request().connection().remoteAddress().toString();
            // Get the query parameter "name"
            MultiMap queryParams = context.queryParams();
            String name = queryParams.contains("name") ? queryParams.get("name") : "unknown";
            // Write a json response
            context.json(
                new JsonObject()
                    .put("name", name)
                    .put("address", address)
                    .put("message", "Hello " + name + " connected from " + address)
            );
        });
        return router;
    }

    private Pool pgPool(AppConfig appConfig) {
        return PgBuilder.pool()
            .with(appConfig.poolOptions())
            .connectingTo(appConfig.pgConnectOptions())
            .using(vertx)
            .build();
    }

    /**
     * Configure logging from logging.properties file.
     * When using custom JUL logging properties, named it to vertx-default-jul-vertx-default-jul-logging.properties
     * or set java.util.logging.config.file system property to locate the properties file.
     *
     * The method load logging config manually.
     */
    private static void setupLogging() throws IOException {
        try (InputStream is = MainVerticle.class.getResourceAsStream("/logging.properties")) {
            LogManager.getLogManager().readConfiguration(is);
        }
    }

}
