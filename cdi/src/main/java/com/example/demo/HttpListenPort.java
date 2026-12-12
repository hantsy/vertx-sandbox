package com.example.demo;

import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class HttpListenPort {
    private volatile int port = -1;

    public int port() {
        return port;
    }

    public void set(int port) {
        this.port = port;
    }
}