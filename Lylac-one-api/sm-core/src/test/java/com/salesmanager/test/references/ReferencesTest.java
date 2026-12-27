package com.salesmanager.test.references;

import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Disabled;
import org.springframework.boot.test.context.SpringBootTest;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.reference.country.CountryService;
import com.salesmanager.core.business.services.reference.language.LanguageService;
import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.country.CountryDescription;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.test.configuration.ConfigurationTest;

@SpringBootTest	(classes = {ConfigurationTest.class})
@Disabled
public class ReferencesTest {
	

	
	@Inject
	LanguageService languageService;
	
	@Inject
	CountryService countryService;
	
	//@Test
	@Disabled
	public void testReferences() throws ServiceException {
		
		Language en = new Language();
		en.setCode("en");
		en.setSortOrder(0);
		
		languageService.save(en);
		
		Language es = new Language();
		es.setCode("es");
		es.setSortOrder(0);
		
		languageService.save(es);
		
		
		List<Language> langs = languageService.getLanguages();
		
		System.out.println("Language size " + langs.size());
		
		Country us = new Country();
		us.setIsoCode("US");
		
		CountryDescription us_en = new CountryDescription();
		us_en.setLanguage(en);
		us_en.setCountry(us);
		us_en.setName("United States");
		
		us.getDescriptions().add(us_en);
		
		CountryDescription us_es = new CountryDescription();
		us_es.setLanguage(es);
		us_es.setCountry(us);
		us_es.setName("Estados Unidos");
		
		us.getDescriptions().add(us_es);
		
		countryService.save(us);
		
		Country c = countryService.getByCode("US");
		
		System.out.println(c.getId());
		
		
		
		System.out.println("***********Done**************");
		
		
		
	}

}
