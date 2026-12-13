package com.salesmanager.core.business.modules.email;

import java.io.StringWriter;
import java.util.Locale;
import jakarta.inject.Inject;
import com.salesmanager.core.business.utils.Validate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.stereotype.Component;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.Body;
import software.amazon.awssdk.services.ses.model.Content;
import software.amazon.awssdk.services.ses.model.Destination;
import software.amazon.awssdk.services.ses.model.Message;
import software.amazon.awssdk.services.ses.model.SendEmailRequest;

/**
 * AWS HTML email sender (AWS SDK for Java v2, SES).
 * 
 * @author carlsamson
 *
 */
@Component("sesEmailSender")
public class SESEmailSenderImpl implements EmailModule {

  @Inject
  private Configuration freemarkerMailConfiguration;
  
  @Value("${config.emailSender.region}")
  private String region;

  private final static String TEMPLATE_PATH = "templates/email";

  // The configuration set to use for this email. If you do not want to use a
  // configuration set, comment the following variable and the
  // .configurationSetName(CONFIGSET) argument below.
  //static final String CONFIGSET = "ConfigSet";


  // The email body for recipients with non-HTML email clients.
  static final String TEXTBODY =
      "This email was sent through Amazon SES " + "using the AWS SDK for Java.";

  @Override
  public void send(Email email) throws Exception {



      //String eml = email.getFrom();

      Validate.notNull(region,"AWS region is null");

      Region sesRegion = sesRegion(region);

      SendEmailRequest request = SendEmailRequest.builder()
          .destination(Destination.builder().toAddresses(email.getTo()).build())
          .message(Message.builder()
              .body(Body.builder()
                  .html(Content.builder().charset("UTF-8").data(prepareHtml(email)).build())
                  .text(Content.builder().charset("UTF-8").data(TEXTBODY).build())
                  .build())
              .subject(Content.builder().charset("UTF-8").data(email.getSubject()).build())
              .build())
          .source(email.getFromEmail())
          // Comment or remove the next line if you are not using a
          // configuration set
          //.configurationSetName(CONFIGSET)
          .build();

      try (SesClient client = sesClient(sesRegion)) {
        client.sendEmail(request);
      }


  }

  /**
   * SDK v1 read {@code config.emailSender.region} as a {@code Regions} enum constant name
   * ({@code Regions.valueOf(region.toUpperCase())}, for example US_EAST_1 or us_east_1) and failed
   * with an IllegalArgumentException for an unknown name. SDK v2 uses region ids (us-east-1), so the
   * same property values are converted and unknown regions are still rejected.
   */
  static Region sesRegion(String region) {
    String id = region.toLowerCase(Locale.ROOT).replace('_', '-');
    Region sesRegion = Region.of(id);
    if (!Region.regions().contains(sesRegion)) {
      throw new IllegalArgumentException("Unknown AWS region " + region);
    }
    return sesRegion;
  }

  /**
   * Credentials come from the SDK default provider chain, as with SDK v1. The caller closes the client.
   */
  protected SesClient sesClient(Region sesRegion) {
    return SesClient.builder().region(sesRegion).build();
  }

  private String prepareHtml(Email email) throws Exception {


    freemarkerMailConfiguration.setClassForTemplateLoading(DefaultEmailSenderImpl.class, "/");
    Template htmlTemplate = freemarkerMailConfiguration.getTemplate(new StringBuilder(TEMPLATE_PATH)
            .append("/").append(email.getTemplateName()).toString());
    final StringWriter htmlWriter = new StringWriter();
    try {
      htmlTemplate.process(email.getTemplateTokens(), htmlWriter);
    } catch (TemplateException e) {
      throw new MailPreparationException("Can't generate HTML mail", e);
    }

    return htmlWriter.toString();

  }

  @Override
  public void setEmailConfig(EmailConfig emailConfig) {
    // TODO Auto-generated method stub

  }

}
