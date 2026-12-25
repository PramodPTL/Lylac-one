package com.salesmanager.test.shop.integration.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import com.lylac.erp.jobs.application.JobWorker;
import com.lylac.erp.jobs.domain.OutboxMessage;
import com.lylac.erp.jobs.infrastructure.OutboxMessageRepository;
import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.modules.email.EmailConfig;
import com.salesmanager.core.business.services.merchant.MerchantStoreService;
import com.salesmanager.core.business.services.system.EmailService;
import com.salesmanager.core.model.customer.CustomerGender;
import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.model.customer.PersistableCustomer;
import com.salesmanager.shop.model.customer.address.Address;
import com.salesmanager.shop.store.facade.email.QueuedEmails;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Audit BUG-02 and SEC-06: a password reset request gets the same answer whether or not the account
 * exists, even while the mail server cannot be reached (as in this test environment, whose configured
 * server is not reachable). The e-mail is queued in the outbox and sent by the job worker, which keeps
 * a failed message and sends it once the store's mail server answers.
 */
@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
// Its own context, and so its own test database (OwnTestDatabase): the worker sends the 20 oldest
// pending messages, so other classes' unsent e-mails must not be ahead of this test's.
@org.springframework.test.context.TestPropertySource(properties = "lylac.test.context=password-reset-mail-outage")
class PasswordResetMailOutageIntegrationTest extends ServicesTestSupport {

  private static final String STORE = "?store=" + Constants.DEFAULT_STORE;
  private static final String RETURN_URL = "http://localhost:4200";

  @Autowired
  private JobWorker jobWorker;

  @Autowired
  private OutboxMessageRepository outbox;

  @Autowired
  private EmailService emailService;

  @Autowired
  private MerchantStoreService merchantStoreService;

  @Autowired
  private JavaMailSenderImpl mailSender;

  @Test
  void aCustomerResetAnswersTheSameForKnownAndUnknownAccountsWhileMailIsDown() {
    String email = "outage-customer@default.test";
    register(email, "Outage1pass");

    ResponseEntity<String> known = post("/api/v1/customer/password/reset/request" + STORE, email);
    ResponseEntity<String> unknown = post("/api/v1/customer/password/reset/request" + STORE,
        "nobody-outage@default.test");

    assertEquals(HttpStatus.OK, status(known), known.getBody());
    assertEquals(HttpStatus.OK, status(unknown), unknown.getBody());
    assertEquals(unknown.getBody(), known.getBody(), "same body");
    assertEquals(1, queuedFor(email).size(), "the e-mail is queued for the real account");
    assertEquals(0, queuedFor("nobody-outage@default.test").size(), "and nothing for the unknown one");
  }

  @Test
  void anAdminResetAnswersTheSameForKnownAndUnknownAccountsWhileMailIsDown() {
    String admin = "outage-admin@default.test";
    if (!userExists(Constants.DEFAULT_STORE, admin)) {
      createStoreAdmin(Constants.DEFAULT_STORE, admin, "Outage1pass");
    }

    ResponseEntity<String> known = post("/api/v1/user/password/reset/request" + STORE, admin);
    ResponseEntity<String> unknown = post("/api/v1/user/password/reset/request" + STORE,
        "nobody-admin@default.test");

    assertEquals(HttpStatus.OK, status(known), known.getBody());
    assertEquals(HttpStatus.OK, status(unknown), unknown.getBody());
    assertEquals(unknown.getBody(), known.getBody(), "same body");
    assertEquals(1, queuedFor(admin).size(), "the e-mail is queued for the real account");
  }

  @Test
  void theWorkerKeepsAFailedMessageAndSendsItWhenTheMailServerAnswers() throws Exception {
    String storeCode = "mailretry";
    if (!storeExists(storeCode)) {
      createStore(storeCode);
    }
    String email = "outage-retry@default.test";
    register(email, "Retry1pass");
    String host = mailSender.getHost();
    int port = mailSender.getPort();
    String protocol = mailSender.getProtocol();
    try (FakeSmtpServer smtp = new FakeSmtpServer()) {
      EmailConfig config = new EmailConfig();
      config.setHost("127.0.0.1");
      config.setPort(String.valueOf(smtp.port()));
      config.setProtocol("smtp");
      emailService.saveEmailConfiguration(config, merchantStoreService.getByCode(storeCode));

      assertEquals(HttpStatus.OK,
          status(post("/api/v1/customer/password/reset/request?store=" + storeCode, email)));

      jobWorker.runOnce();
      OutboxMessage failed = queuedFor(email).get(0);
      assertEquals("PENDING", failed.getStatus(), "kept for another try while the server is down");
      assertEquals(1, failed.getAttempts());
      assertNotNull(failed.getLastError());

      smtp.start();
      jobWorker.runOnce();
      OutboxMessage delivered = queuedFor(email).get(0);
      assertEquals("SENT", delivered.getStatus(), String.valueOf(delivered.getLastError()));
      assertTrue(smtp.recipients().contains(email), "delivered to " + smtp.recipients());
    } finally {
      // the shared mail sender keeps the last store's settings; put the test defaults back
      mailSender.setHost(host);
      mailSender.setPort(port);
      mailSender.setProtocol(protocol);
    }
  }

  private List<OutboxMessage> queuedFor(String recipient) {
    return outbox.findAll().stream()
        .filter(m -> QueuedEmails.CHANNEL.equals(m.getChannel()) && recipient.equals(m.getRecipient()))
        .toList();
  }

  private ResponseEntity<String> post(String path, String username) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body = "{\"username\":\"" + username + "\",\"returnUrl\":\"" + RETURN_URL + "\"}";
    return testRestTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
  }

  private static HttpStatus status(ResponseEntity<?> response) {
    return HttpStatus.valueOf(response.getStatusCode().value());
  }

  private void register(String email, String password) {
    ResponseEntity<String> login = testRestTemplate.postForEntity("/api/v1/customer/login" + STORE,
        new HttpEntity<>(new com.salesmanager.shop.store.security.AuthenticationRequest(email, password)),
        String.class);
    if (login.getStatusCode().is2xxSuccessful()) {
      return;
    }
    PersistableCustomer customer = new PersistableCustomer();
    customer.setEmailAddress(email);
    customer.setPassword(password);
    customer.setGender(CustomerGender.F.name());
    customer.setLanguage("en");
    Address billing = new Address();
    billing.setFirstName("Mail");
    billing.setLastName("Outage");
    billing.setCountry("IN");
    customer.setBilling(billing);
    customer.setStoreCode(Constants.DEFAULT_STORE);
    ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/customer/register" + STORE,
        new HttpEntity<>(customer, getHeader()), String.class);
    assertEquals(HttpStatus.OK, status(response), response.getBody());
  }

  /**
   * A minimal SMTP server on a local port that refuses connections until {@link #start()}; then it
   * accepts every message and records its recipients.
   */
  private static final class FakeSmtpServer implements AutoCloseable {

    private final int port;
    private final List<String> recipients = new CopyOnWriteArrayList<>();
    private ServerSocket server;

    FakeSmtpServer() throws IOException {
      try (ServerSocket probe = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
        port = probe.getLocalPort();
      }
    }

    int port() {
      return port;
    }

    List<String> recipients() {
      return recipients;
    }

    void start() throws IOException {
      server = new ServerSocket(port, 50, InetAddress.getLoopbackAddress());
      Thread thread = new Thread(this::serve, "fake-smtp");
      thread.setDaemon(true);
      thread.start();
    }

    private void serve() {
      while (!server.isClosed()) {
        try (Socket socket = server.accept();
            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII)) {
          reply(out, "220 fake smtp");
          boolean data = false;
          for (String line = in.readLine(); line != null; line = in.readLine()) {
            if (data) {
              if (".".equals(line)) {
                data = false;
                reply(out, "250 queued");
              }
              continue;
            }
            String command = line.toUpperCase();
            if (command.startsWith("EHLO") || command.startsWith("HELO")) {
              reply(out, "250 fake");
            } else if (command.startsWith("RCPT TO:")) {
              recipients.add(line.substring(8).replaceAll("[<> ]", ""));
              reply(out, "250 ok");
            } else if (command.startsWith("DATA")) {
              data = true;
              reply(out, "354 go on");
            } else if (command.startsWith("QUIT")) {
              reply(out, "221 bye");
              break;
            } else {
              reply(out, "250 ok");
            }
          }
        } catch (IOException e) {
          // closed
        }
      }
    }

    private static void reply(Writer out, String line) throws IOException {
      out.write(line + "\r\n");
      out.flush();
    }

    @Override
    public void close() throws IOException {
      if (server != null) {
        server.close();
      }
    }
  }
}
