import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static java.nio.charset.StandardCharsets.UTF_8;

public class ModelHub {
    record Review(String id, String text, String label) {}
    record Output(String d, String q) {}

    // Stable IDs keep the mock responses aligned even if the example file is reordered.
    static final Map<String, Output> MOCKS = Map.of(
        "01", new Output("pos", "pos"),
        "02", new Output("neu", "pos"),
        "03", new Output("neg", "neg"),
        "04", new Output("neg", "neu"),
        "05", new Output("neu", "neu"),
        "06", new Output("pos", "timeout")
    );

    static List<Review> readExamples(Path path) throws IOException {
        var lines = Files.readAllLines(path, UTF_8);
        if (lines.isEmpty() || !lines.getFirst().equals("id,text,label"))
            throw new IllegalArgumentException("Expected id,text,label");
        var rows = new ArrayList<Review>();
        var seen = new HashSet<String>();
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",", -1);
            if (fields.length != 3 || !MOCKS.containsKey(fields[0]) || !seen.add(fields[0])
                || fields[1].isBlank() || !Set.of("pos", "neg", "neu").contains(fields[2]))
                throw new IllegalArgumentException("Invalid or duplicate review: " + line);
            rows.add(new Review(fields[0], fields[1], fields[2]));
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("No reviews");
        return rows;
    }

    static String quote(String text) {
        var out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c < 32) out.append(String.format("\\u%04x", (int) c));
            else {
                if (c == '"' || c == '\\') out.append('\\');
                out.append(c);
            }
        }
        return out.append('"').toString();
    }

    static String predictions(List<Review> reviews) {
        var rows = new StringJoiner(",", "[", "]");
        for (Review r : reviews) {
            Output p = MOCKS.get(r.id);
            rows.add("""
                {"id":%s,"text":%s,"label":%s,"d":%s,"q":%s}
                """.formatted(quote(r.id), quote(r.text), quote(r.label), quote(p.d), quote(p.q)));
        }
        return rows.toString();
    }

    static String score(List<Review> reviews, boolean pairedOnly) {
        int countD = 0, countQ = 0, correctD = 0, correctQ = 0;
        for (Review r : reviews) {
            Output p = MOCKS.get(r.id);
            boolean validD = !p.d.equals("timeout"), validQ = !p.q.equals("timeout");
            if (pairedOnly && !(validD && validQ)) continue;
            if (validD) countD++;
            if (validQ) countQ++;
            if (r.label.equals(p.d)) correctD++;
            if (r.label.equals(p.q)) correctQ++;
        }
        return """
            {"d":{"correct":%d,"total":%d},"q":{"correct":%d,"total":%d}}
            """.formatted(correctD, countD, correctQ, countQ);
    }

    static String report(List<Review> reviews) {
        return """
            {"paired":%s,"valid":%s,"rows":%s}
            """.formatted(score(reviews, true), score(reviews, false), predictions(reviews));
    }

    static void send(HttpExchange exchange, int status, String mime, String body) throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(UTF_8);
            exchange.getResponseHeaders().set("Content-Type", mime + "; charset=utf-8");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8081;
        var reviews = readExamples(Path.of("examples", "reviews.csv"));
        String page = Files.readString(Path.of("index.html"));
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                send(exchange, 405, "text/plain", "GET only");
                return;
            }
            switch (exchange.getRequestURI().getPath()) {
                case "/" -> send(exchange, 200, "text/html", page);
                case "/api/predictions" -> send(exchange, 200, "application/json", predictions(reviews));
                case "/api/report" -> send(exchange, 200, "application/json", report(reviews));
                default -> send(exchange, 404, "text/plain", "Not found");
            }
        });
        server.start();
        System.out.println("ModelHub http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }
}
