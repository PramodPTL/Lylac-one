package com.salesmanager.core.business.modules.cms.migration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.content.infinispan.CmsStaticContentFileManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.CacheManager;
import com.salesmanager.core.business.modules.cms.impl.VendorCacheManager;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.business.modules.cms.product.infinispan.CmsImageFileManagerImpl;

/**
 * One-off import of the Infinispan 9.4 CMS export into the Infinispan 16 store (B3c).
 *
 * <p>Off unless {@code lylac.cms.import.dir} is set. Properties:
 * <ul>
 * <li>{@code lylac.cms.import.dir}: the export directory written by tools/files-migration;</li>
 * <li>{@code lylac.cms.import.mode}: {@code import} (default: import, then verify) or
 * {@code verify} (read and compare only, for example after a restart);</li>
 * <li>{@code lylac.cms.import.allow-non-empty}: default false, the import refuses a target that
 * already has CMS data;</li>
 * <li>{@code lylac.cms.import.exit}: default true, stop the CMS caches (flushes the write-behind
 * store) and exit the application when done, with exit code 0 (OK), 3 (verification failed) or 1
 * (error).</li>
 * </ul>
 * A report is written next to the manifest as {@code import-report-<mode>-<time>.txt}.
 */
@Component
@ConditionalOnProperty(name = "lylac.cms.import.dir")
public class CmsFilesImportRunner implements ApplicationRunner {

	private static final Logger LOGGER = LoggerFactory.getLogger(CmsFilesImportRunner.class);

	private final ApplicationContext context;
	private final CmsFilesImport importer;
	private final String dir;
	private final String mode;
	private final boolean allowNonEmpty;
	private final boolean exit;
	private final String cmsMethod;

	public CmsFilesImportRunner(ApplicationContext context,
			@Qualifier("infinispanProductAssetsManager") CacheManager productCache,
			@Qualifier("infinispanStaticAssetsManager") CacheManager staticCache,
			@Qualifier("downloadsManager") CacheManager downloadsCache,
			@Qualifier("defaultProductAssetsManager") ProductAssetsManager productAssets,
			@Qualifier("defaultContentAssetsManager") ContentAssetsManager contentAssets,
			Environment environment,
			@Value("${config.cms.method}") String cmsMethod) {
		this.context = context;
		this.importer = new CmsFilesImport(Arrays.asList(productCache, staticCache, downloadsCache),
				(CmsImageFileManagerImpl) productAssets, (CmsStaticContentFileManagerImpl) contentAssets);
		// read from the Environment: the legacy PropertyPlaceholderConfigurer of shopizer-core-config.xml
		// only knows its own properties files and system properties, not command-line arguments
		this.dir = environment.getProperty("lylac.cms.import.dir");
		this.mode = environment.getProperty("lylac.cms.import.mode", "import");
		this.allowNonEmpty = environment.getProperty("lylac.cms.import.allow-non-empty", Boolean.class, false);
		this.exit = environment.getProperty("lylac.cms.import.exit", Boolean.class, true);
		this.cmsMethod = cmsMethod;
	}

	@Override
	public void run(ApplicationArguments args) {
		int code;
		try {
			if (!"default".equals(cmsMethod)) {
				throw new IllegalStateException("config.cms.method is '" + cmsMethod + "'; the import needs 'default' (Infinispan)");
			}
			if (!"import".equals(mode) && !"verify".equals(mode)) {
				throw new IllegalArgumentException("lylac.cms.import.mode must be import or verify, not " + mode);
			}
			Path path = Paths.get(dir).toAbsolutePath().normalize();
			CmsFilesImport.Result result = importer.run(path, "import".equals(mode), allowNonEmpty);
			Path report = path.resolve("import-report-" + mode + "-"
					+ LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt");
			Files.write(report, ("mode: " + mode + "\nexport: " + path + "\n" + result).getBytes(StandardCharsets.UTF_8));
			LOGGER.info("CMS files {}: {} (report {})", mode, result.ok() ? "OK" : "FAILED", report);
			code = result.ok() ? 0 : 3;
		} catch (Exception e) {
			LOGGER.error("CMS files " + mode + " failed", e);
			code = 1;
		}
		if (exit) {
			try {
				VendorCacheManager.getInstance().getManager().stop();
			} catch (Exception e) {
				LOGGER.error("Could not stop the CMS caches", e);
				code = 1;
			}
			final int exitCode = code;
			System.exit(SpringApplication.exit(context, () -> exitCode));
		}
	}
}
