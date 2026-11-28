package software.ulpgc.kata5;

import com.google.gson.Gson;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

public final class Webservice {

    private static final String SERVICE_NAME = "fibonacci_service_v1";
    private final String id;
    private final String host;
    private final int port;
    private final String consul;


    public Webservice(String id, String host, int port, String consul) {
        this.id = id;
        this.host = host;
        this.port = port;
        this.consul = consul;
    }

    public void start() throws IOException, InterruptedException {
        Javalin app = Javalin.create(this::init).start(host, port);
        try {
            register();
            System.out.println("Registered : " + id + " (" + SERVICE_NAME + ") as " + host() + ":" + port);
        } catch (IOException | InterruptedException | RuntimeException failure) {
            app.stop();
            throw failure;
        }

    }

    private void register() throws IOException, InterruptedException {
        try(HttpClient client = client()) {
            HttpResponse<String> response = client.send(requestWith(json()),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new IOException("Invalid response code (HTTP " + response.statusCode() + "): " + response.body());
            }
        }

    }

    private HttpRequest requestWith(String json) {
        return HttpRequest.newBuilder(URI.create(consul).resolve("/v1/agent/service/register"))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(json))
                .build();
    }

    private String host() {
        return isLocalHost() ? "host.docker.internal" : host;
    }

    private boolean isLocalHost() {
        return "localhost".equals(host) ||
                "127.0.0.1".equals(host) ||
                "0.0.0.0".equals(host);
    }

    private String healthUrl() {
        return "http://" + host() + ":" + port + "/health";
    }

    private String json() {
        return new Gson().toJson(Map.of(
                "ID", id,
                "Name", SERVICE_NAME,
                "Address", host(),
                "Port", port,
                "Check", Map.of(
                        "HTTP", healthUrl(),
                        "Interval", "5s",
                        "Timeout", "2s",
                        "DeregisterCriticalServiceAfter", "10m"
                )
        ));
    }

    private static HttpClient client() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();
    }




    private void init(JavalinConfig config) {
        config.routes.get("/", this::fibonacci);
        config.routes.get("/health", this::health);
    }

    private void fibonacci(Context context) {
        String rawN = context.queryParam("n");
        int terms = rawN == null ? 10 : Integer.parseInt(rawN);
        if (terms < 0) terms = 0;
        if (terms > 47) terms = 47;
        context.header("X-Node", id);
        context.result(new Gson().toJson(fibonacciSequence(terms)));
    }

    private int[] fibonacciSequence(int n) {
        int[] result = new int[n];
        int a = 0;
        int b = 1;
        for (int i = 0; i < n; i++) {
            result[i] = a;
            a = b;
            b += result[i];
        }
        return result;
    }

    private void health(Context context) {
        context.result("OK");
    }


}














