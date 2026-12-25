package com.salesmanager.shop.model.storefront.analytics;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * A pharmacy's storefront activity (storefront plan R6): counters summed over the chosen days. The
 * numbers are approximate: repeats and automated visitors are not fully removed.
 */
public class ReadableStorefrontActivity implements Serializable {

	private static final long serialVersionUID = 1L;

	private int days;
	private String from;
	private String to;
	private boolean approximate = true;
	private List<Section> sections = new ArrayList<>();
	private List<ProductCount> products = new ArrayList<>();
	private Searches searches = new Searches();
	private List<OfferCount> offers = new ArrayList<>();
	private long checkoutsStarted;

	public int getDays() {
		return days;
	}

	public void setDays(int days) {
		this.days = days;
	}

	public String getFrom() {
		return from;
	}

	public void setFrom(String from) {
		this.from = from;
	}

	public String getTo() {
		return to;
	}

	public void setTo(String to) {
		this.to = to;
	}

	public boolean isApproximate() {
		return approximate;
	}

	public void setApproximate(boolean approximate) {
		this.approximate = approximate;
	}

	public List<Section> getSections() {
		return sections;
	}

	public void setSections(List<Section> sections) {
		this.sections = sections;
	}

	public List<ProductCount> getProducts() {
		return products;
	}

	public void setProducts(List<ProductCount> products) {
		this.products = products;
	}

	public Searches getSearches() {
		return searches;
	}

	public void setSearches(Searches searches) {
		this.searches = searches;
	}

	public List<OfferCount> getOffers() {
		return offers;
	}

	public void setOffers(List<OfferCount> offers) {
		this.offers = offers;
	}

	public long getCheckoutsStarted() {
		return checkoutsStarted;
	}

	public void setCheckoutsStarted(long checkoutsStarted) {
		this.checkoutsStarted = checkoutsStarted;
	}

	/** A home page section: how often it came into view, and how often its banner was clicked. */
	public static class Section implements Serializable {
		private static final long serialVersionUID = 1L;
		private String section;
		private long seen;
		private long clicks;

		public String getSection() {
			return section;
		}

		public void setSection(String section) {
			this.section = section;
		}

		public long getSeen() {
			return seen;
		}

		public void setSeen(long seen) {
			this.seen = seen;
		}

		public long getClicks() {
			return clicks;
		}

		public void setClicks(long clicks) {
			this.clicks = clicks;
		}
	}

	public static class ProductCount implements Serializable {
		private static final long serialVersionUID = 1L;
		private Long productId;
		private String name;
		private long views;
		private long addedToCart;

		public Long getProductId() {
			return productId;
		}

		public void setProductId(Long productId) {
			this.productId = productId;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public long getViews() {
			return views;
		}

		public void setViews(long views) {
			this.views = views;
		}

		public long getAddedToCart() {
			return addedToCart;
		}

		public void setAddedToCart(long addedToCart) {
			this.addedToCart = addedToCart;
		}
	}

	/** Searches: all, those with no result, and the words kept because they name something in the store. */
	public static class Searches implements Serializable {
		private static final long serialVersionUID = 1L;
		private long total;
		private long noResult;
		private List<TermCount> terms = new ArrayList<>();

		public long getTotal() {
			return total;
		}

		public void setTotal(long total) {
			this.total = total;
		}

		public long getNoResult() {
			return noResult;
		}

		public void setNoResult(long noResult) {
			this.noResult = noResult;
		}

		public List<TermCount> getTerms() {
			return terms;
		}

		public void setTerms(List<TermCount> terms) {
			this.terms = terms;
		}
	}

	public static class TermCount implements Serializable {
		private static final long serialVersionUID = 1L;
		private String term;
		private long count;

		public String getTerm() {
			return term;
		}

		public void setTerm(String term) {
			this.term = term;
		}

		public long getCount() {
			return count;
		}

		public void setCount(long count) {
			this.count = count;
		}
	}

	public static class OfferCount implements Serializable {
		private static final long serialVersionUID = 1L;
		private String code;
		private long copied;
		private long applied;

		public String getCode() {
			return code;
		}

		public void setCode(String code) {
			this.code = code;
		}

		public long getCopied() {
			return copied;
		}

		public void setCopied(long copied) {
			this.copied = copied;
		}

		public long getApplied() {
			return applied;
		}

		public void setApplied(long applied) {
			this.applied = applied;
		}
	}
}
