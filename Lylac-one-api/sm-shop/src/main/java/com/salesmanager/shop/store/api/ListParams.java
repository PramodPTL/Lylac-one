package com.salesmanager.shop.store.api;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.model.common.CriteriaOrderBy;
import com.salesmanager.shop.store.api.exception.RestApiException;

/**
 * Lylac-One: the shared reading of a list request's paging and sorting parameters (ADR 0050).
 *
 * <p>Every list takes {@code page} (counted from 0), {@code count} (rows a page; {@code size} is
 * accepted as another name for it), {@code sort} (one field of the list's own whitelist) and
 * {@code direction} ({@code asc} or {@code desc}). A page or count out of range is brought back
 * into range; a sort field or direction the list does not know is refused with 400, so no
 * caller can sort by an arbitrary property.
 */
public final class ListParams {

	public static final String SORT_ERROR = "LIST_SORT";
	public static final String DIRECTION_ERROR = "LIST_DIRECTION";
	public static final String FILTER_ERROR = "LIST_FILTER";

	/**
	 * Response header with the matching row count, for lists whose body stays a plain array so
	 * that existing callers keep working (ADR 0050). The CORS policy exposes it.
	 */
	public static final String TOTAL_HEADER = "X-Total-Count";

	private ListParams() {
	}

	/** The page asked for, counted from 0; a missing or negative page is the first. */
	public static int page(Integer page) {
		return page == null || page < 0 ? 0 : page;
	}

	/**
	 * Rows a page: {@code count}, else {@code size}, else the list's default, kept between 1 and
	 * {@link PageSize#MAX}.
	 */
	public static int count(Integer count, Integer size, int defaultCount) {
		Integer asked = count != null ? count : size;
		int value = asked == null || asked < 1 ? defaultCount : asked;
		return Math.max(1, PageSize.cap(value));
	}

	/**
	 * The sort field: blank gives {@code fallback}; anything outside {@code type}'s constants
	 * (matched without regard to case) is refused.
	 */
	public static <E extends Enum<E>> E sort(String sort, Class<E> type, E fallback) {
		if (StringUtils.isBlank(sort)) {
			return fallback;
		}
		String wanted = sort.trim().toUpperCase(Locale.ROOT);
		for (E constant : type.getEnumConstants()) {
			if (constant.name().equals(wanted)) {
				return constant;
			}
		}
		throw new RestApiException(SORT_ERROR, "sort must be one of " + Arrays.stream(type.getEnumConstants())
				.map(e -> e.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", ")));
	}

	/** {@code asc} or {@code desc}, without regard to case; blank gives {@code fallback}. */
	public static CriteriaOrderBy direction(String direction, CriteriaOrderBy fallback) {
		if (StringUtils.isBlank(direction)) {
			return fallback;
		}
		switch (direction.trim().toLowerCase(Locale.ROOT)) {
		case "asc":
			return CriteriaOrderBy.ASC;
		case "desc":
			return CriteriaOrderBy.DESC;
		default:
			throw new RestApiException(DIRECTION_ERROR, "direction must be asc or desc");
		}
	}

	/**
	 * One page of a list held in memory, for short lists only; sets {@link #TOTAL_HEADER}.
	 */
	public static <T> java.util.List<T> slice(java.util.List<T> all, int page, int count,
			jakarta.servlet.http.HttpServletResponse response) {
		if (response != null) {
			response.setHeader(TOTAL_HEADER, String.valueOf(all.size()));
		}
		long from = (long) page * count;
		if (from >= all.size()) {
			return java.util.Collections.emptyList();
		}
		return all.subList((int) from, (int) Math.min(all.size(), from + count));
	}

	/**
	 * {@code day} ({@code yyyy-MM-dd}) plus {@code plusDays} days, for filters on a date column
	 * (no time of day, such as an order's purchase date); null for a blank value.
	 */
	public static java.util.Date day(String day, int plusDays, String name) {
		if (StringUtils.isBlank(day)) {
			return null;
		}
		try {
			return java.sql.Date.valueOf(java.time.LocalDate.parse(day.trim()).plusDays(plusDays));
		} catch (java.time.format.DateTimeParseException e) {
			throw new RestApiException(FILTER_ERROR, name + " must be a date (yyyy-MM-dd)");
		}
	}

	/** Pages needed for {@code total} rows of {@code count} each; 0 rows need 0 pages. */
	public static int totalPages(long total, int count) {
		if (total <= 0 || count <= 0) {
			return 0;
		}
		return (int) ((total + count - 1) / count);
	}
}
