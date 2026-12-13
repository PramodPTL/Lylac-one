package com.salesmanager.test.modules.gcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.api.gax.paging.Page;
import com.google.cloud.NoCredentials;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * B3d: google-cloud-storage now comes from the Google Cloud libraries BOM (2.x, with grpc and
 * OpenTelemetry). This checks that the client works on the application's classpath with the calls
 * GCPStaticContentAssetsManagerImpl and GCPProductContentFileManager make (create, get, list,
 * delete), against a local stub of the JSON API. No network, no credentials.
 */
public class GcsClientCompatibilityTest {

	private HttpServer server;
	private final List<String> calls = Collections.synchronizedList(new ArrayList<>());
	private Storage storage;

	@BeforeEach
	public void setUp() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/", this::handle);
		server.start();
		storage = StorageOptions.http()
				.setHost("http://127.0.0.1:" + server.getAddress().getPort())
				.setProjectId("lylac-test")
				.setCredentials(NoCredentials.getInstance())
				.build().getService();
	}

	@AfterEach
	public void tearDown() throws Exception {
		storage.close();
		server.stop(0);
	}

	@Test
	public void createGetListDeleteWork() {
		BlobInfo info = BlobInfo.newBuilder(BlobId.of("lylac-bucket", "files/STORE1/LOGO/logo.png"))
				.setContentType("LOGO").build();
		Blob created = storage.create(info, "png".getBytes(StandardCharsets.UTF_8));
		assertEquals("files/STORE1/LOGO/logo.png", created.getName());

		assertNull(storage.get(BlobId.of("lylac-bucket", "files/STORE1/LOGO/missing.png")));

		Page<Blob> page = storage.list("lylac-bucket", Storage.BlobListOption.prefix("files/STORE1/"));
		List<String> names = new ArrayList<>();
		page.iterateAll().forEach(b -> names.add(b.getName()));
		assertEquals(List.of("files/STORE1/LOGO/logo.png"), names);

		assertTrue(storage.delete("lylac-bucket", "files/STORE1/LOGO/logo.png"));

		synchronized (calls) {
			assertTrue(calls.get(0).startsWith("POST /upload/storage/v1/b/lylac-bucket/o"), calls.toString());
			assertTrue(calls.stream().anyMatch(c -> c.startsWith("GET /storage/v1/b/lylac-bucket/o/files%2FSTORE1%2FLOGO%2Fmissing.png")
					|| c.startsWith("GET /storage/v1/b/lylac-bucket/o/files/STORE1/LOGO/missing.png")), calls.toString());
			assertTrue(calls.stream().anyMatch(c -> c.startsWith("DELETE /storage/v1/b/lylac-bucket/o/")), calls.toString());
		}
	}

	private void handle(HttpExchange ex) throws java.io.IOException {
		String method = ex.getRequestMethod();
		String path = ex.getRequestURI().getRawPath();
		ex.getRequestBody().readAllBytes();
		calls.add(method + " " + path + "?" + ex.getRequestURI().getRawQuery());
		String object = "{\"kind\":\"storage#object\",\"bucket\":\"lylac-bucket\",\"name\":\"files/STORE1/LOGO/logo.png\","
				+ "\"generation\":\"1\",\"size\":\"3\",\"contentType\":\"LOGO\"}";
		int status;
		String body;
		if ("POST".equals(method) && path.startsWith("/upload/")) {
			status = 200;
			body = object;
		} else if ("GET".equals(method) && path.equals("/storage/v1/b/lylac-bucket/o")) {
			status = 200;
			body = "{\"kind\":\"storage#objects\",\"items\":[" + object + "]}";
		} else if ("DELETE".equals(method)) {
			status = 204;
			body = "";
		} else {
			status = 404;
			body = "{\"error\":{\"code\":404,\"message\":\"No such object\"}}";
		}
		byte[] out = body.getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", "application/json");
		ex.sendResponseHeaders(status, status == 204 ? -1 : out.length);
		if (status != 204) {
			try (OutputStream os = ex.getResponseBody()) {
				os.write(out);
			}
		} else {
			ex.close();
		}
	}
}
