package com.example.demo;

import io.vertx.core.Future;
import io.vertx.core.VerticleBase;
import io.vertx.core.http.HttpServer;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.BodyHandler;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;

import java.util.logging.Level;
import java.util.logging.Logger;

@Dependent
public class MainVerticle extends VerticleBase {
    private static final Logger LOGGER = Logger.getLogger(MainVerticle.class.getName());

    private final PostsHandler postsHandler;
    private final DataInitializer dataInitializer;
    private final HttpListenPort listenPort;

    private HttpServer server;

    @Inject
    public MainVerticle(
        PostsHandler postsHandler,
        DataInitializer dataInitializer,
        HttpListenPort listenPort
    ) {
        this.postsHandler = postsHandler;
        this.dataInitializer = dataInitializer;
        this.listenPort = listenPort;
    }

    @Override
    public Future<?> start() throws Exception {
        LOGGER.log(Level.INFO, "Starting HTTP server...");

        var appConfig = AppConfig.from(config());

        var router = routes(postsHandler);

        return dataInitializer.init()
            .compose(v -> vertx.createHttpServer()
                .requestHandler(router)
                .listen(appConfig.httpPort())
                .onSuccess(s -> {
                    this.server = s;
                    listenPort.set(s.actualPort());
                    LOGGER.log(Level.INFO, "HTTP server started on port " + s.actualPort());
                })
                .onFailure(event -> LOGGER.log(Level.SEVERE, "Failed to start HTTP server:" + event.getMessage()))
            );
    }

    public int actualPort() {
        return server == null ? -1 : server.actualPort();
    }

    @Override
    public Future<?> stop() throws Exception {
        return super.stop();
    }

    private Router routes(PostsHandler handlers) {

        Router router = Router.router(vertx);
        router.get("/posts").produces("application/json").handler(handlers::all);
        router.post("/posts").consumes("application/json").handler(BodyHandler.create()).handler(handlers::save);
        router.get("/posts/:id").produces("application/json").handler(handlers::get).failureHandler(frc -> frc.response().setStatusCode(404).end());
        router.put("/posts/:id").consumes("application/json").handler(BodyHandler.create()).handler(handlers::update);
        router.delete("/posts/:id").handler(handlers::delete);

        router.get("/hello").handler(rc -> rc.response().end("Hello from my route"));

        return router;
    }

}