package com.lylac.erp.imports.api;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.lylac.erp.access.domain.ErpPermissions;
import com.lylac.erp.common.security.RequiresErpPermission;
import com.lylac.erp.common.security.RequiresFeature;
import com.lylac.erp.common.web.ErpWebConfiguration;
import com.lylac.erp.entitlement.domain.ErpFeatures;
import com.lylac.erp.imports.application.ImportService;
import com.lylac.erp.imports.application.Importer;
import com.lylac.erp.imports.domain.ImportJob;

/** Data import: check a CSV file (dry run), read its error report, then commit it (plan V9.5). */
@RestController
@RequestMapping(ErpWebConfiguration.BASE + "/imports")
@RequiresFeature(ErpFeatures.IMPORT)
@RequiresErpPermission(ErpPermissions.IMPORT_MANAGE)
public class ImportsApi {

	private final ImportService imports;

	public ImportsApi(ImportService imports) {
		this.imports = imports;
	}

	public record FileInput(String kind, String fileName, String content) {
	}

	public record JobView(Long id, String kind, String fileName, String status, int rowCount, int errorCount,
			List<Importer.RowError> errors, String result, String createdBy, Instant createdAt, String committedBy,
			Instant committedAt) {
	}

	private JobView view(ImportJob j, boolean withErrors) {
		List<Importer.RowError> errors = withErrors ? imports.errors(j) : List.of();
		return new JobView(j.getId(), j.getKind(), j.getFileName(), j.getStatus(), j.getRowCount(), j.getErrorCount(),
				errors.size() > 500 ? errors.subList(0, 500) : errors, j.getResult(), j.getCreatedBy(), j.getCreatedAt(),
				j.getCommittedBy(), j.getCommittedAt());
	}

	@GetMapping
	public List<JobView> list() {
		return imports.list().stream().map(j -> view(j, false)).toList();
	}

	@GetMapping("/templates/{kind}")
	public ResponseEntity<String> template(@PathVariable String kind) {
		return csv(imports.template(kind), kind.toLowerCase() + "-template.csv");
	}

	/** The dry run: checks every row and keeps the file with its report. Nothing is imported. */
	@PostMapping
	public JobView check(@RequestBody FileInput in) {
		return view(imports.check(in.kind(), in.fileName(), in.content()), true);
	}

	@GetMapping("/{id}")
	public JobView get(@PathVariable Long id) {
		return view(imports.get(id), true);
	}

	@GetMapping("/{id}/errors.csv")
	public ResponseEntity<String> errors(@PathVariable Long id) {
		return csv(imports.errorReport(id), "import-" + id + "-errors.csv");
	}

	@PostMapping("/{id}/commit")
	public JobView commit(@PathVariable Long id) {
		return view(imports.commit(id), false);
	}

	private static ResponseEntity<String> csv(String body, String name) {
		return ResponseEntity.ok().contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name).body(body);
	}
}
