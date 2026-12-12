package com.example.demo;

import io.reactivex.rxjava3.core.Completable;
import io.vertx.rxjava3.core.AbstractVerticle;
import io.vertx.rxjava3.core.http.HttpServer;
import io.vertx.rxjava3.ext.web.Router;
import io.vertx.rxjava3.ext.web.handler.BodyHandler;
import io.vertx.rxjava3.pgclient.PgBuilder;
import io.vertx.rxjava3.sqlclient.Pool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MainVerticle extends AbstractVerticle {
    private static final Logger log = LoggerFactory.getLogger(MainVerticle.class);

    private HttpServer server;

    @Override
    public Completable rxStart() {
        log.info("Starting HTTP server...");

        var appConfig = AppConfig.from(config());

        var pgPool = pgPool(appConfig);

        var postRepository = PostRepository.create(pgPool);

        var postHandlers = PostsHandler.create(postRepository);

        var initializer = DataInitializer.create(pgPool);

        var router = routes(postHandlers);

        return initializer.init()
            .andThen(vertx.createHttpServer()
                .requestHandler(router)
                .rxListen(appConfig.httpPort())
                .doOnSuccess(s -> {
                    this.server = s;
                    log.info("HTTP server started on port {}", s.actualPort());
                })
                .doOnError(throwable -> log.error("Failed to start HTTP server: {}", throwable.getMessage()))
                .ignoreElement()
            );
    }

    public int actualPort() {
        return server == null ? -1 : server.actualPort();
    }

    @Override
    public Completable rxStop() {
        log.info("Stopping HTTP server...");
        return super.rxStop();
    }

    private Router routes(PostsHandler handlers) {

        Router router = Router.router(vertx);
        router.get("/posts").produces("application/json").handler(handlers::all);

        router.post("/posts").consumes("application/json")
            .handler(BodyHandler.create())
            .handler(handlers::save);

        router.get("/posts/:id").produces("application/json")
            .handler(handlers::get)
            .failureHandler(frc -> frc.response().setStatusCode(404).end());

        router.put("/posts/:id")
            .consumes("application/json")
            .handler(BodyHandler.create())
            .handler(handlers::update);

        router.delete("/posts/:id")
            .handler(handlers::delete);

        router.get("/hello").handler(rc -> rc.response().end("Hello from my route"));

        return router;
    }

    private Pool pgPool(AppConfig appConfig) {
        return PgBuilder.pool()
            .with(appConfig.poolOptions())
            .connectingTo(appConfig.pgConnectOptions())
            .using(vertx)
            .build();
    }

}