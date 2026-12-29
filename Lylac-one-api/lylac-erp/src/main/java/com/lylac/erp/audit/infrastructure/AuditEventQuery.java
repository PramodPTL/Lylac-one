package com.lylac.erp.audit.infrastructure;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import com.lylac.erp.audit.domain.AuditModule;

/** The audit trail of one business, paged, filtered and sorted in SQL. It only reads: records are never changed. */
@Component
public class AuditEventQuery {

	public record Row(Long id, Integer branchId, String actor, String entityType, String entityId, String action,
			String before, String after, String ipAddress, Instant occurredAt) {
	}

	/** Null leaves a filter out. {@code from} is included and {@code until} is not. */
	public record Filter(String text, Instant from, Instant until, String user, String action, AuditModule module,
			String entityType) {
	}

	/** The module of a record as SQL; built from the enum's own names only. */
	private static final String MODULE = Arrays.stream(AuditModule.values()).filter(m -> !m.entityTypes().isEmpty())
			.map(m -> "when e.entity_type in (" + m.entityTypes().stream().map(t -> "'" + t + "'").collect(Collectors.joining(", "))
					+ ") then '" + m.name() + "'")
			.collect(Collectors.joining(" ", "case ", " else '" + AuditModule.OTHER.name() + "' end"));

	/** The orders the list may take; each is a fixed SQL fragment. */
	private static final Map<String, String> ORDERS = Map.of("date", "e.occurred_at", "user",
			"lower(coalesce(e.actor_name, ''))", "action", "e.action", "module", MODULE);

	private static final String FROM = " from lylac_erp.erp_audit_event e where e.business_id = :business ";

	private final NamedParameterJdbcTemplate jdbc;

	public AuditEventQuery(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public static List<String> sorts() {
		return List.of("date", "user", "action", "module");
	}

	public long count(Integer businessId, Filter filter) {
		MapSqlParameterSource p = new MapSqlParameterSource("business", businessId);
		return jdbc.queryForObject("select count(*)" + FROM + where(filter, p), p, Long.class);
	}

	/** One page; ties are broken by the record's id, so a row is on one page only. */
	public List<Row> page(Integer businessId, Filter filter, String sort, boolean descending, int limit, long offset) {
		String order = ORDERS.get(sort);
		if (order == null) {
			throw new IllegalArgumentException("sort");
		}
		String direction = descending ? " desc" : " asc";
		MapSqlParameterSource p = new MapSqlParameterSource("business", businessId).addValue("limit", limit)
				.addValue("offset", offset);
		return jdbc.query("select e.id, e.branch_id, e.actor_name, e.entity_type, e.entity_id, e.action, e.before_json, "
				+ "e.after_json, e.ip_address, e.occurred_at" + FROM + where(filter, p) + "order by " + order + direction
				+ ", e.id" + direction + " limit :limit offset :offset", p,
				(rs, i) -> new Row(rs.getLong("id"), rs.getObject("branch_id", Integer.class), rs.getString("actor_name"),
						rs.getString("entity_type"), rs.getString("entity_id"), rs.getString("action"), rs.getString("before_json"),
						rs.getString("after_json"), rs.getString("ip_address"), rs.getTimestamp("occurred_at").toInstant()));
	}

	/** Who has a record in the business's trail, by name. */
	public List<String> users(Integer businessId) {
		return jdbc.queryForList("select distinct e.actor_name" + FROM + "and e.actor_name is not null order by 1",
				Map.of("business", businessId), String.class);
	}

	/** What was done, as recorded. */
	public List<String> actions(Integer businessId) {
		return jdbc.queryForList("select distinct e.action" + FROM + "order by 1", Map.of("business", businessId), String.class);
	}

	private static String where(Filter f, MapSqlParameterSource p) {
		List<String> and = new ArrayList<>();
		if (f.text() != null && !f.text().isBlank()) {
			p.addValue("text", f.text().trim().toLowerCase(Locale.ROOT));
			and.add("(" + List.of("e.actor_name", "e.entity_type", "e.entity_id", "e.action", "e.ip_address", "e.before_json",
					"e.after_json").stream().map(c -> "position(:text in lower(" + c + ")) > 0").collect(Collectors.joining(" or "))
					+ ")");
		}
		if (f.from() != null) {
			p.addValue("from", Timestamp.from(f.from()));
			and.add("e.occurred_at >= :from");
		}
		if (f.until() != null) {
			p.addValue("until", Timestamp.from(f.until()));
			and.add("e.occurred_at < :until");
		}
		if (f.user() != null) {
			p.addValue("user", f.user());
			and.add("e.actor_name = :user");
		}
		if (f.action() != null) {
			p.addValue("action", f.action());
			and.add("e.action = :action");
		}
		if (f.module() != null) {
			p.addValue("module", f.module().name());
			and.add(MODULE + " = :module");
		}
		if (f.entityType() != null) {
			p.addValue("entityType", f.entityType());
			and.add("e.entity_type = :entityType");
		}
		return and.isEmpty() ? "" : "and " + String.join(" and ", and) + " ";
	}
}
