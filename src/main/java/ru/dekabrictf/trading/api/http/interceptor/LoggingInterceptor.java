package ru.dekabrictf.trading.api.http.interceptor;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import java.io.IOException;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class LoggingInterceptor implements Interceptor {

    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        long start = System.currentTimeMillis();

        log.debug("➡️ " + request.method() + " " + request.url());

        Response response = chain.proceed(request);

        long duration = System.currentTimeMillis() - start;
        String status = response.isSuccessful() ? "✅" : "❌";
        log.debug(status + " " + response.code() + " " + request.url() + " [" + duration + "ms]");

        return response;
    }
}