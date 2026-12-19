package com.salesmanager.test.shop.integration.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Uploaded files (system audit AUD-02): a name is never a path, and a served file cannot run as
 * part of the API's origin whatever it holds or whatever the browser asks for.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class UploadedFileSafetyIntegrationTest extends ServicesTestSupport {

  private static final String SCRIPT = "<html><script>alert(1)</script></html>";

  @Test
  void aFileNameThatIsAPathIsRefused() {
    for (String name : List.of("../escape.txt", "folder/escape.txt", "folder\\escape.txt")) {
      ResponseEntity<String> response = upload("/api/v1/private/file", "file", name, MediaType.TEXT_PLAIN);
      assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), name + ": " + response.getBody());
    }
  }

  @Test
  void anUploadedPageIsServedSandboxedAndAsADownload() {
    ResponseEntity<String> uploaded = upload("/api/v1/private/file", "file", "active.html", MediaType.TEXT_HTML);
    assertEquals(HttpStatus.CREATED, uploaded.getStatusCode(), uploaded.getBody());

    ResponseEntity<String> served = browse("/static/files/DEFAULT/active.html");

    assertEquals(HttpStatus.OK, served.getStatusCode(), served.getBody());
    assertEquals("sandbox", served.getHeaders().getFirst("Content-Security-Policy"));
    assertEquals("nosniff", served.getHeaders().getFirst("X-Content-Type-Options"));
    assertEquals("attachment", served.getHeaders().getFirst("Content-Disposition"));
  }

  @Test
  void anImageKeepsItsOwnTypeWhateverTheBrowserAsksFor() {
    // markup under an image name must still be answered as an image
    ResponseEntity<String> uploaded = upload("/api/v1/private/file", "file", "picture.png", MediaType.IMAGE_PNG);
    assertEquals(HttpStatus.CREATED, uploaded.getStatusCode(), uploaded.getBody());

    ResponseEntity<String> served = browse("/static/files/DEFAULT/IMAGE/picture.png");

    assertEquals(HttpStatus.OK, served.getStatusCode(), served.getBody());
    assertEquals(MediaType.IMAGE_PNG, served.getHeaders().getContentType());
    assertEquals("nosniff", served.getHeaders().getFirst("X-Content-Type-Options"));
    assertNull(served.getHeaders().getFirst("Content-Disposition"));
  }

  @Test
  void severalFilesKeepTheirOwnNames() {
    ResponseEntity<String> uploaded = upload("/api/v1/private/files", "file[]", "kept-name.txt",
        MediaType.TEXT_PLAIN);
    assertEquals(HttpStatus.CREATED, uploaded.getStatusCode(), uploaded.getBody());

    ResponseEntity<String> served = browse("/static/files/DEFAULT/kept-name.txt");

    assertEquals(HttpStatus.OK, served.getStatusCode(), served.getBody());
    assertTrue(served.getBody().contains("alert(1)"), served.getBody());
  }

  private ResponseEntity<String> browse(String url) {
    HttpHeaders headers = new HttpHeaders();
    headers.set(HttpHeaders.ACCEPT, "text/html,application/xhtml+xml,*/*;q=0.8");
    return testRestTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  private ResponseEntity<String> upload(String url, String part, String name, MediaType type) {
    HttpHeaders partHeaders = new HttpHeaders();
    partHeaders.setContentType(type);
    ByteArrayResource content = new ByteArrayResource(SCRIPT.getBytes(StandardCharsets.UTF_8)) {
      @Override
      public String getFilename() {
        return name;
      }
    };
    MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
    body.add(part, new HttpEntity<>(content, partHeaders));
    HttpHeaders headers = getHeader();
    headers.setContentType(MediaType.MULTIPART_FORM_DATA);
    return testRestTemplate.exchange(url + "?store=" + STORE_A, HttpMethod.POST, new HttpEntity<>(body, headers),
        String.class);
  }
}
