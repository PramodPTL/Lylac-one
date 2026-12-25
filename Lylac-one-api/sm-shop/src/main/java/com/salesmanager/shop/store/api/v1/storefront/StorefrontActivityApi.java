package com.salesmanager.shop.store.api.v1.storefront;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.StorefrontRuleException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.shop.model.storefront.analytics.PersistableStorefrontEvents;
import com.salesmanager.shop.model.storefront.analytics.ReadableStorefrontActivity;
import com.salesmanager.shop.store.facade.storefront.StorefrontActivityFacade;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Storefront counters (storefront plan R6, ADR 0048). The public write takes counters only: no
 * personal field, at most 20 events, and at most 30 requests a minute from one address. The
 * address is used for that limit in memory and never stored. Every route answers 404 while the
 * analytics switch is off.
 */
@RestController
@RequestMapping("/api/v1")
public class StorefrontActivityApi {

	static final int REQUESTS_PER_MINUTE = 30;

	private final StorefrontActivityFacade activity;
	private final Map<String, AtomicInteger> window = new ConcurrentHashMap<>();
	private volatile long windowMinute = -1;

	public StorefrontActivityApi(StorefrontActivityFacade activity) {
		this.activity = activity;
	}

	@PostMapping("/store/events")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Count storefront events; no personal data is taken")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public void events(@RequestBody(required = false) PersistableStorefrontEvents body,
			@Parameter(hidden = true) MerchantStore merchantStore, HttpServletRequest request) {
		activity.requireOn();
		limit(request.getRemoteAddr());
		activity.record(merchantStore, body);
	}

	@GetMapping("/private/activity")
	@Operation(summary = "The pharmacy's storefront activity, approximate")
	@Parameters({ @Parameter(name = "store", in = ParameterIn.QUERY, schema = @Schema(type = "string", defaultValue = "DEFAULT")) })
	public ReadableStorefrontActivity storeActivity(@RequestParam(defaultValue = "7") int days,
			@Parameter(hidden = true) MerchantStore merchantStore, @Parameter(hidden = true) Language language) {
		return activity.activity(merchantStore, days, language);
	}

	/** At most {@link #REQUESTS_PER_MINUTE} requests a minute from one address; the counts are forgotten each minute. */
	private void limit(String address) {
		long minute = System.currentTimeMillis() / 60_000L;
		if (minute != windowMinute) {
			synchronized (window) {
				if (minute != windowMinute) {
					window.clear();
					windowMinute = minute;
				}
			}
		}
		if (window.computeIfAbsent(String.valueOf(address), key -> new AtomicInteger()).incrementAndGet() > REQUESTS_PER_MINUTE) {
			throw new StorefrontRuleException(Reason.TOO_MANY, "EVENT_RATE", "Too many events; try again in a minute.");
		}
	}
}
