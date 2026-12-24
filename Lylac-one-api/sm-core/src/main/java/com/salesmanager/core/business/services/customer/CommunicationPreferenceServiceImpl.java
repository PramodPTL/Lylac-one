package com.salesmanager.core.business.services.customer;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.repositories.customer.CustomerCommunicationPreferenceRepository;
import com.salesmanager.core.business.repositories.customer.CustomerRepository;
import com.salesmanager.core.business.repositories.customer.CustomerStoreRepository;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Category;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Channel;
import com.salesmanager.core.model.customer.CustomerCommunicationPreference.Source;

@Service
public class CommunicationPreferenceServiceImpl implements CommunicationPreferenceService {

	private final CustomerCommunicationPreferenceRepository preferences;
	private final CustomerStoreRepository links;
	private final CustomerRepository customers;

	public CommunicationPreferenceServiceImpl(CustomerCommunicationPreferenceRepository preferences,
			CustomerStoreRepository links, CustomerRepository customers) {
		this.preferences = preferences;
		this.links = links;
		this.customers = customers;
	}

	@Override
	@Transactional(readOnly = true)
	public List<CustomerCommunicationPreference> list(Long customerId) {
		return preferences.findByCustomerIdOrderByIdAsc(customerId);
	}

	@Override
	@Transactional(readOnly = true)
	public List<Integer> linkedStores(Long customerId) {
		return links.merchantIdsOf(customerId);
	}

	private record Key(Integer merchantId, Channel channel, Category category) {
	}

	private static Key key(CustomerCommunicationPreference row) {
		return new Key(row.getMerchantId(), row.getChannel(), row.getCategory());
	}

	@Override
	@Transactional
	public List<CustomerCommunicationPreference> replace(Customer customer, String consentTextVersion, Source source,
			List<Choice> choices) {
		Objects.requireNonNull(consentTextVersion, "consentTextVersion");
		// One change at a time per customer, so two saves cannot both add the same row.
		customers.lockById(customer.getId());
		Set<Integer> linked = new HashSet<>(links.merchantIdsOf(customer.getId()));
		Set<Key> wanted = new HashSet<>();
		for (Choice choice : choices) {
			if (choice.channel() == null || choice.category() == null) {
				throw new InvalidChoiceException("Each choice needs a channel and a category");
			}
			if (choice.merchantId() != null && !linked.contains(choice.merchantId())) {
				throw new InvalidChoiceException("You can only choose for pharmacies you have used");
			}
			if (!wanted.add(new Key(choice.merchantId(), choice.channel(), choice.category()))) {
				throw new InvalidChoiceException("A choice is given twice");
			}
		}
		Map<Key, CustomerCommunicationPreference> existing = preferences.findByCustomerIdOrderByIdAsc(customer.getId())
				.stream().collect(Collectors.toMap(CommunicationPreferenceServiceImpl::key, Function.identity(), (a, b) -> a));
		Instant now = Instant.now();
		for (Choice choice : choices) {
			Key k = new Key(choice.merchantId(), choice.channel(), choice.category());
			CustomerCommunicationPreference row = existing.get(k);
			if (row == null) {
				row = new CustomerCommunicationPreference();
				row.setCustomerId(customer.getId());
				row.setMerchantId(choice.merchantId());
				row.setChannel(choice.channel());
				row.setCategory(choice.category());
			} else if (row.isOptedIn() == choice.optedIn() && consentTextVersion.equals(row.getConsentTextVersion())) {
				continue; // unchanged: keep when and where it was made
			}
			row.setOptedIn(choice.optedIn());
			row.setConsentTextVersion(consentTextVersion);
			row.setSource(source);
			row.setUpdatedAt(now);
			preferences.save(row);
		}
		existing.forEach((k, row) -> {
			if (!wanted.contains(k)) {
				preferences.delete(row);
			}
		});
		preferences.flush();
		return preferences.findByCustomerIdOrderByIdAsc(customer.getId());
	}

	@Override
	@Transactional(readOnly = true)
	public boolean isOptedIn(Long customerId, Integer merchantId, Channel channel, Category category) {
		return preferences.findByCustomerIdOrderByIdAsc(customerId).stream()
				.anyMatch(row -> Objects.equals(row.getMerchantId(), merchantId) && row.getChannel() == channel
						&& row.getCategory() == category && row.isOptedIn());
	}

	@Override
	@Transactional
	public void deleteAll(Long customerId) {
		preferences.deleteByCustomerId(customerId);
	}
}
