package com.salesmanager.test.modules.aws;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.modules.email.Email;
import com.salesmanager.core.business.modules.email.SESEmailSenderImpl;

import freemarker.template.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;

/**
 * SESEmailSenderImpl on AWS SDK v2 with a mocked SesClient (no network, no credentials).
 */
public class SesEmailSenderTest {

	private SesClient ses;
	private Region usedRegion;
	private SESEmailSenderImpl sender;

	@BeforeEach
	public void setUp() {
		ses = mock(SesClient.class);
		sender = new SESEmailSenderImpl() {
			@Override
			protected SesClient sesClient(Region sesRegion) {
				usedRegion = sesRegion;
				return ses;
			}
		};
		ReflectionTestUtils.setField(sender, "freemarkerMailConfiguration", new Configuration(Configuration.VERSION_2_3_31));
	}

	@Test
	public void sendsTheSameEmailFieldsAsSdkV1() throws Exception {
		ReflectionTestUtils.setField(sender, "region", "US_EAST_1");

		sender.send(email());

		ArgumentCaptor<SendEmailRequest> captor = ArgumentCaptor.forClass(SendEmailRequest.class);
		verify(ses).sendEmail(captor.capture());
		verify(ses).close();
		SendEmailRequest request = captor.getValue();
		assertEquals(Region.US_EAST_1, usedRegion);
		assertEquals(List.of("customer@example.com"), request.destination().toAddresses());
		assertEquals("orders@example.com", request.source());
		assertEquals("Your order", request.message().subject().data());
		assertEquals("UTF-8", request.message().subject().charset());
		assertEquals("<p>Hello Asha</p>\n", request.message().body().html().data());
		assertEquals("UTF-8", request.message().body().html().charset());
		assertEquals("This email was sent through Amazon SES using the AWS SDK for Java.",
				request.message().body().text().data());
		assertEquals("UTF-8", request.message().body().text().charset());
	}

	@Test
	public void lowerCaseEnumStyleRegionStillWorks() throws Exception {
		// sm-core/src/main/resources/profiles/aws/shopizer-core.properties uses us_east_1
		ReflectionTestUtils.setField(sender, "region", "ap_south_1");

		sender.send(email());

		assertEquals(Region.AP_SOUTH_1, usedRegion);
	}

	@Test
	public void unknownRegionIsRejectedBeforeSending() {
		ReflectionTestUtils.setField(sender, "region", "MOON_BASE_1");

		assertThrows(IllegalArgumentException.class, () -> sender.send(email()));
		verify(ses, never()).sendEmail(any(SendEmailRequest.class));
	}

	@Test
	public void missingRegionIsRejected() {
		ReflectionTestUtils.setField(sender, "region", null);

		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> sender.send(email()));
		assertEquals("AWS region is null", e.getMessage());
	}

	private static Email email() {
		Email email = new Email();
		email.setTo("customer@example.com");
		email.setFromEmail("orders@example.com");
		email.setFrom("Demo Pharmacy");
		email.setSubject("Your order");
		email.setTemplateName("ses_test_template.ftl");
		email.setTemplateTokens(Collections.singletonMap("NAME", "Asha"));
		return email;
	}
}
