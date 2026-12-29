package com.lylac.erp.common.web;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.lylac.erp.common.error.ErpException;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Paging and sorting of ERP lists (ADR 0050).
 *
 * <p>A list takes {@code page} (from 0), {@code count} (or {@code size}) rows a page, {@code sort}
 * (a key of the list's own {@link Sorts}) and {@code direction} ({@code asc} or {@code desc}). The
 * body stays the plain array it always was, so existing callers keep working; the number of
 * matching rows goes in the {@value #TOTAL_HEADER} header. Without these parameters a list answers
 * exactly what it answered before: its first page, in its old order, of its old size.
 */
public final class ErpPaging {

	/** Response header with the number of rows that match, on every page. */
	public static final String TOTAL_HEADER = "X-Total-Count";

	/** The most rows a page may hold, unless the list's default is larger. */
	public static final int MAX = 200;

	private ErpPaging() {
	}

	/** The request's paging parameters, read by the controller. */
	public record Request(Integer page, Integer count, Integer size, String sort, String direction) {

		public static Request of(Integer page, Integer count, Integer size, String sort, String direction) {
			return new Request(page, count, size, sort, direction);
		}

		/** The first page of a list's default size and order (callers that send nothing). */
		public static Request first() {
			return new Request(null, null, null, null, null);
		}
	}

	/**
	 * A list's sort keys, each mapped to fixed entity properties, plus its default. Only these keys
	 * reach a query, so a caller cannot sort by an arbitrary property.
	 */
	public static final class Sorts {
		private final Map<String, Sort> keys = new LinkedHashMap<>();
		private final String defaultKey;
		private final Sort.Direction defaultDirection;
		private final Sort tieBreak;

		private Sorts(String defaultKey, Sort.Direction defaultDirection, Sort tieBreak) {
			this.defaultKey = defaultKey;
			this.defaultDirection = defaultDirection;
			this.tieBreak = tieBreak;
		}

		/** Sorts whose default is {@code key} in {@code direction}; ties are broken by {@code id}. */
		public static Sorts by(String key, Sort.Direction direction, String... properties) {
			Sorts sorts = new Sorts(key, direction, Sort.by("id"));
			return sorts.and(key, properties);
		}

		/**
		 * Adds {@code key}, sorting by {@code properties} in that order; a property written
		 * {@code -property} is sorted the opposite way from the others.
		 */
		public Sorts and(String key, String... properties) {
			keys.put(key, Sort.by(properties));
			return this;
		}

		public List<String> keys() {
			return new ArrayList<>(keys.keySet());
		}

		Sort resolve(String key, String direction) {
			String chosen = key == null || key.isBlank() ? defaultKey : key.trim().toLowerCase(Locale.ROOT);
			Sort base = keys.get(chosen);
			if (base == null) {
				throw new ErpException(org.springframework.http.HttpStatus.BAD_REQUEST, "LIST_SORT",
						"sort must be one of " + String.join(", ", keys.keySet()));
			}
			Sort.Direction dir = direction(direction, defaultDirection);
			List<Sort.Order> orders = new ArrayList<>();
			// a property written "-name" sorts the other way round from the rest
			base.forEach(order -> orders.add(order.getProperty().startsWith("-")
					? new Sort.Order(dir.isAscending() ? Sort.Direction.DESC : Sort.Direction.ASC, order.getProperty().substring(1))
					: new Sort.Order(dir, order.getProperty())));
			tieBreak.forEach(order -> {
				if (orders.stream().noneMatch(o -> o.getProperty().equals(order.getProperty()))) {
					orders.add(new Sort.Order(dir, order.getProperty()));
				}
			});
			return Sort.by(orders);
		}
	}

	/** Page, size and order for {@code request}, with {@code defaultCount} rows when none is asked for. */
	public static Pageable pageable(Request request, int defaultCount, Sorts sorts) {
		Request r = request == null ? Request.first() : request;
		int page = r.page() == null || r.page() < 0 ? 0 : r.page();
		Integer asked = r.count() != null ? r.count() : r.size();
		int max = Math.max(MAX, defaultCount);
		int count = asked == null || asked < 1 ? defaultCount : Math.min(asked, max);
		Sort sort = sorts == null ? Sort.unsorted() : sorts.resolve(r.sort(), r.direction());
		return PageRequest.of(page, count, sort);
	}

	/**
	 * The sort key of a list that is not read through Spring Data (plain SQL): one of
	 * {@code allowed}, or {@code fallback} when none is asked for; anything else is refused.
	 */
	public static String key(Request request, List<String> allowed, String fallback) {
		String asked = request == null ? null : request.sort();
		if (asked == null || asked.isBlank()) {
			return fallback;
		}
		String key = asked.trim().toLowerCase(Locale.ROOT);
		if (!allowed.contains(key)) {
			throw new ErpException(org.springframework.http.HttpStatus.BAD_REQUEST, "LIST_SORT",
					"sort must be one of " + String.join(", ", allowed));
		}
		return key;
	}

	/** True when the list is to be sorted from the largest down; {@code fallback} when no direction is asked for. */
	public static boolean descending(Request request, boolean fallback) {
		Sort.Direction d = direction(request == null ? null : request.direction(),
				fallback ? Sort.Direction.DESC : Sort.Direction.ASC);
		return d.isDescending();
	}

	/** A filter that takes one of a few fixed values, in capitals; null when it is not used, and anything else is refused. */
	public static String choice(String name, String value, List<String> allowed) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String chosen = value.trim().toUpperCase(Locale.ROOT);
		if (!allowed.contains(chosen)) {
			throw new ErpException(org.springframework.http.HttpStatus.BAD_REQUEST, "LIST_FILTER",
					name + " must be one of " + String.join(", ", allowed));
		}
		return chosen;
	}

	/** The moment a day starts, for a filter on a moment; null for no day. */
	public static java.time.Instant startOf(java.time.LocalDate day) {
		return day == null ? null : day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant();
	}

	/** The moment a day is over; null for no day. */
	public static java.time.Instant endOf(java.time.LocalDate day) {
		return day == null ? null : startOf(day.plusDays(1));
	}

	/** The page's rows, with the total in the header. */
	public static <T> List<T> respond(Page<T> page, HttpServletResponse response) {
		total(response, page.getTotalElements());
		return page.getContent();
	}

	/** Sets the total header, when there is a response to set it on. */
	public static void total(HttpServletResponse response, long total) {
		if (response != null) {
			response.setHeader(TOTAL_HEADER, String.valueOf(total));
		}
	}

	/**
	 * One page of a list already held in memory (short lists computed from other data, such as
	 * stock totals per product); sets the total header.
	 */
	public static <T> List<T> slice(List<T> all, Pageable pageable, HttpServletResponse response) {
		total(response, all.size());
		long from = pageable.getOffset();
		if (from >= all.size()) {
			return List.of();
		}
		return all.subList((int) from, (int) Math.min(all.size(), from + pageable.getPageSize()));
	}

	private static Sort.Direction direction(String value, Sort.Direction fallback) {
		if (value == null || value.isBlank()) {
			return fallback;
		}
		return Arrays.stream(Sort.Direction.values()).filter(d -> d.name().equalsIgnoreCase(value.trim())).findFirst()
				.orElseThrow(() -> new ErpException(org.springframework.http.HttpStatus.BAD_REQUEST, "LIST_DIRECTION",
						"direction must be asc or desc"));
	}
}
