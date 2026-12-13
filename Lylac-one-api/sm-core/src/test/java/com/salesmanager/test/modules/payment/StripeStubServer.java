package com.salesmanager.test.modules.payment;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.stripe.Stripe;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Local stand-in for the Stripe API (JDK HttpServer on 127.0.0.1, no network, no real keys).
 * stripe-java is pointed at it with {@link Stripe#overrideApiBase(String)}; every request is
 * recorded so the tests can check what the SDK sent.
 */
final class StripeStubServer implements AutoCloseable {

	static final class Recorded {
		final String method;
		final String path;
		final String authorization;
		final Map<String, String> form;

		Recorded(String method, String path, String authorization, Map<String, String> form) {
			this.method = method;
			this.path = path;
			this.authorization = authorization;
			this.form = form;
		}

		@Override
		public String toString() {
			return method + " " + path + " " + form;
		}
	}

	private final HttpServer server;
	private final Map<String, int[]> statuses = new ConcurrentHashMap<>();
	private final Map<String, String> bodies = new ConcurrentHashMap<>();
	private final List<Recorded> requests = Collections.synchronizedList(new ArrayList<>());

	StripeStubServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", this::handle);
		server.start();
		Stripe.overrideApiBase("http://127.0.0.1:" + server.getAddress().getPort());
	}

	/** Answer "METHOD /path" with this status and JSON body. */
	StripeStubServer on(String method, String path, int status, String json) {
		statuses.put(method + " " + path, new int[] { status });
		bodies.put(method + " " + path, json);
		return this;
	}

	List<Recorded> requests() {
		synchronized (requests) {
			return new ArrayList<>(requests);
		}
	}

	private void handle(HttpExchange exchange) throws IOException {
		String method = exchange.getRequestMethod();
		String path = exchange.getRequestURI().getPath();
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		requests.add(new Recorded(method, path, exchange.getRequestHeaders().getFirst("Authorization"), parseForm(body)));

		String key = method + " " + path;
		int status = statuses.containsKey(key) ? statuses.get(key)[0] : 404;
		String json = bodies.getOrDefault(key,
				"{\"error\":{\"type\":\"invalid_request_error\",\"message\":\"stub: no route for " + key + "\"}}");
		byte[] out = json.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.getResponseHeaders().add("Request-Id", "req_stub");
		exchange.sendResponseHeaders(status, out.length);
		try (OutputStream os = exchange.getResponseBody()) {
			os.write(out);
		}
	}

	private static Map<String, String> parseForm(String body) {
		Map<String, String> form = new LinkedHashMap<>();
		if (body == null || body.isEmpty()) {
			return form;
		}
		for (String pair : body.split("&")) {
			int eq = pair.indexOf('=');
			String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
			String v = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
			form.put(k, v);
		}
		return form;
	}

	@Override
	public void close() {
		server.stop(0);
		Stripe.overrideApiBase(Stripe.LIVE_API_BASE);
	}
}
