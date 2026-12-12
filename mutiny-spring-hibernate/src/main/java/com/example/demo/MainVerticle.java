package com.example.demo;

import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.vertx.core.AbstractVerticle;
import io.vertx.mutiny.core.http.HttpServer;
import io.vertx.mutiny.ext.web.Router;
import io.vertx.mutiny.ext.web.handler.BodyHandler;
import org.springframework.stereotype.Component;

import java.util.logging.Level;
import java.util.logging.Logger;

@Component
public class MainVerticle extends AbstractVerticle {
    private static final Logger LOGGER = Logger.getLogger(MainVerticle.class.getName());

    private final PostsHandler postHandlers;
    private final DataInitializer initializer;
    private final AppConfig appConfig;

    private HttpServer server;

    public MainVerticle(PostsHandler postHandlers, DataInitializer initializer, AppConfig appConfig) {
        this.postHandlers = postHandlers;
        this.initializer = initializer;
        this.appConfig = appConfig;
    }

    @Override
    public Uni<Void> asyncStart() {
        LOGGER.log(Level.INFO, "Starting HTTP server...");

        var router = routes(postHandlers);

        return initializer.init()
            .chain(() -> vertx.createHttpServer()
                .requestHandler(router)
                .listen(appConfig.httpPort())
                .onItem().invoke(s -> {
                    this.server = s;
                    LOGGER.log(Level.INFO, "HTTP server started on port: {0}", s.actualPort());
                })
                .replaceWithVoid()
            );
    }

    public int actualPort() {
        return server == null ? -1 : server.actualPort();
    }

    private Router routes(PostsHandler handlers) {
        Router router = Router.router(vertx);
        router.get("/posts").produces("application/json")
            .handler(handlers::all);
        router.post("/posts").consumes("application/json")
            .handler(BodyHandler.create())
            .handler(handlers::save);
        router.get("/posts/:id").produces("application/json")
            .handler(handlers::get)
            .failureHandler(frc -> frc.response().setStatusCode(404).endAndAwait());
        router.put("/posts/:id").consumes("application/json")
            .handler(BodyHandler.create())
            .handler(handlers::update);
        router.delete("/posts/:id")
            .handler(handlers::delete);

        router.get("/hello").handler(rc -> rc.response().end("Hello from my route"));

        return router;
    }
}