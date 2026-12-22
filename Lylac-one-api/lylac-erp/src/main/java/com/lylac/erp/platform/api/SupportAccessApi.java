package com.lylac.erp.platform.api;

import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.platform.application.SupportAccessService;
import com.lylac.erp.platform.domain.SupportGrant;

/** A pharmacy owner's support access grants (plan V11.3): give Lylac-One support a limited look at the books. */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/support-access")
public class SupportAccessApi {

	private final SupportAccessService support;

	public SupportAccessApi(SupportAccessService support) {
		this.support = support;
	}

	public record GrantInput(int hours, String reason) {
	}

	public record GrantView(Long id, String reason, String grantedBy, Instant grantedAt, Instant expiresAt,
			Instant revokedAt, String revokedBy, boolean active) {
		static GrantView of(SupportGrant g) {
			return new GrantView(g.getId(), g.getReason(), g.getGrantedByName(), g.getCreatedAt(), g.getExpiresAt(),
					g.getRevokedAt(), g.getRevokedByName(), g.activeAt(Instant.now()));
		}
	}

	@GetMapping
	public List<GrantView> list() {
		return support.mine().stream().map(GrantView::of).toList();
	}

	@PostMapping
	public GrantView grant(@RequestBody GrantInput in) {
		return GrantView.of(support.grant(in.hours(), in.reason()));
	}

	@DeleteMapping("/{id}")
	public GrantView revoke(@PathVariable Long id) {
		return GrantView.of(support.revoke(id));
	}
}
