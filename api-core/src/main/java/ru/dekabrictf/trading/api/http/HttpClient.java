package ru.dekabrictf.trading.api.http;

import java.io.IOException;

public interface HttpClient {
    HttpResponse execute(HttpRequest request) throws IOException;
    void shutdown();
}