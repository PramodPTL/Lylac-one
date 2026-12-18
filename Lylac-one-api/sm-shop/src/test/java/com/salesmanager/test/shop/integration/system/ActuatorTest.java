package com.salesmanager.test.shop.integration.system;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.application.ShopApplication;



@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
public class ActuatorTest {
	
	  @Inject
	  private TestRestTemplate testRestTemplate;
	
	
	  @Test
	  public void testPing() throws Exception {
		  HttpHeaders headers = new HttpHeaders();
		  headers.setContentType(MediaType.APPLICATION_JSON);
		  
		  HttpEntity<Object> entity = new HttpEntity<Object>(headers);

	      final ResponseEntity<Void> response = testRestTemplate.
	    		  exchange("/actuator/health", HttpMethod.GET, entity, Void.class);
	      // The ping component's own path (/actuator/health/ping) is hidden because
	      // management.endpoint.health.show-components=never, so check the overall health.
	      if (response.getStatusCode() != HttpStatus.OK) {
	          throw new Exception(response.toString());
	      }
	  }

}
