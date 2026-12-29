package com.lylac.erp.imports.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The files one branch has checked or imported, paged, filtered and sorted in SQL. The files' contents and
 * error reports (up to 2 MB each) are not read.
 */
@Component
public class ImportJobQuery {

	public record Row(Long id, String kind, String fileName, String status, int rowCount, int errorCount, String result,
			String createdBy, Instant createdAt, String committedBy, Instant committedAt) {
	}

	/** Null leaves a filter out. {@code from} is included and {@code until} is not. */
	public record Filter(String fileName, String kind, String status, Instant from, Instant until) {
	}

	/** The orders the list may take; each is a fixed SQL fragment. */
	private static final Map<String, String> ORDERS = Map.of("date", "j.created_at", "name",
			"lower(coalesce(j.file_name, ''))", "status", "j.status");

	private static final String FROM = " from lylac_erp.erp_import_job j where j.business_id = :business "
			+ "and j.branch_id = :branch ";

	private final NamedParameterJdbcTemplate jdbc;

	public ImportJobQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public static List<String> sorts() {
		return List.of("date", "name", "status");
	}

	public long count(Integer businessId, Integer branchId, Filter filter) {
		MapSqlParameterSource p = scope(businessId, branchId);
		return jdbc.queryForObject("select count(*)" + FROM + where(filter, p), p, Long.class);
	}

	/** One page; ties are broken by the job's id, so a row is on one page only. */
	public List<Row> page(Integer businessId, Integer branchId, Filter filter, String sort, boolean descending, int limit,
			long offset) {
		String order = ORDERS.get(sort);
		if (order == null) {
			throw new IllegalArgumentException("sort");
		}
		String direction = descending ? " desc" : " asc";
		MapSqlParameterSource p = scope(businessId, branchId).addValue("limit", limit).addValue("offset", offset);
		return jdbc.query("select j.id, j.kind, j.file_name, j.status, j.row_count, j.error_count, j.result, j.created_by, "
				+ "j.created_at, j.committed_by, j.committed_at" + FROM + where(filter, p) + "order by " + order + direction
				+ ", j.id" + direction + " limit :limit offset :offset", p,
				(rs, i) -> new Row(rs.getLong("id"), rs.getString("kind"), rs.getString("file_name"), rs.getString("status"),
						rs.getInt("row_count"), rs.getInt("error_count"), rs.getString("result"), rs.getString("created_by"),
						instant(rs.getTimestamp("created_at")), rs.getString("committed_by"),
						instant(rs.getTimestamp("committed_at"))));
	}

	private static Instant instant(Timestamp t) {
		return t == null ? null : t.toInstant();
	}

	private static MapSqlParameterSource scope(Integer businessId, Integer branchId) {
		return new MapSqlParameterSource("business", businessId).addValue("branch", branchId);
	}

	private static String where(Filter f, MapSqlParameterSource p) {
		List<String> and = new ArrayList<>();
		if (f.fileName() != null && !f.fileName().isBlank()) {
			p.addValue("name", f.fileName().trim().toLowerCase(Locale.ROOT));
			and.add("position(:name in lower(j.file_name)) > 0");
		}
		if (f.kind() != null) {
			p.addValue("kind", f.kind());
			and.add("j.kind = :kind");
		}
		if (f.status() != null) {
			p.addValue("status", f.status());
			and.add("j.status = :status");
		}
		if (f.from() != null) {
			p.addValue("from", Timestamp.from(f.from()));
			and.add("j.created_at >= :from");
		}
		if (f.until() != null) {
			p.addValue("until", Timestamp.from(f.until()));
			and.add("j.created_at < :until");
		}
		return and.isEmpty() ? "" : "and " + String.join(" and ", and) + " ";
	}
}
