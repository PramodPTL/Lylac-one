package com.salesmanager.test.content;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.content.infinispan.CmsStaticContentFileManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.CacheManager;
import com.salesmanager.core.business.modules.cms.impl.CmsFqn;
import com.salesmanager.core.business.modules.cms.migration.CmsFilesImport;
import com.salesmanager.core.business.modules.cms.product.ProductAssetsManager;
import com.salesmanager.core.business.modules.cms.product.infinispan.CmsImageFileManagerImpl;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.test.common.AbstractSalesManagerCoreTestCase;

/**
 * Import of a tools/files-migration export (format lylac-cms-export-v1) into the Infinispan 16
 * CMS store: every entry lands at its exported cache and path, and reads back with the same bytes,
 * through the managers where they can address it.
 */
public class CmsFilesImportTest extends AbstractSalesManagerCoreTestCase {

	@Inject
	@Named("infinispanProductAssetsManager")
	private CacheManager productCache;

	@Inject
	@Named("infinispanStaticAssetsManager")
	private CacheManager staticCache;

	@Inject
	@Named("downloadsManager")
	private CacheManager downloadsCache;

	@Inject
	@Named("defaultProductAssetsManager")
	private ProductAssetsManager productAssets;

	@Inject
	@Named("defaultContentAssetsManager")
	private ContentAssetsManager contentAssets;

	private final ObjectMapper mapper = JsonMapper.builderWithJackson2Defaults().build();

	private CmsFilesImport importer() {
		return new CmsFilesImport(Arrays.asList(productCache, staticCache, downloadsCache),
				(CmsImageFileManagerImpl) productAssets, (CmsStaticContentFileManagerImpl) contentAssets);
	}

	private ArrayNode arr(List<String> l) {
		ArrayNode a = mapper.createArrayNode();
		l.forEach(a::add);
		return a;
	}

	private void node(ArrayNode nodes, String cache, List<String> path, String childName, List<String> childPath) {
		ObjectNode n = nodes.addObject();
		n.put("cache", cache);
		n.set("path", arr(path));
		ArrayNode children = n.putArray("children");
		if (childName != null) {
			ObjectNode c = children.addObject();
			c.put("name", childName);
			c.set("path", arr(childPath));
		}
	}

	private void entry(Path dir, ArrayNode entries, String cache, List<String> path, String name, byte[] content, String file)
			throws Exception {
		Path f = dir.resolve(file);
		Files.createDirectories(f.getParent());
		Files.write(f, content);
		ObjectNode e = entries.addObject();
		e.put("cache", cache);
		e.set("path", arr(path));
		e.put("fileName", name);
		e.put("size", content.length);
		e.put("sha256", sha256(content));
		e.put("file", file);
	}

	private static String sha256(byte[] b) throws Exception {
		StringBuilder sb = new StringBuilder();
		for (byte x : java.security.MessageDigest.getInstance("SHA-256").digest(b)) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}

	private static byte[] bytes(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}

	@Test
	public void importsEveryEntryAtItsPathAndReadsBackTheSameBytes() throws Exception {
		String s = "IMP" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
		CmsStaticContentFileManagerImpl content = (CmsStaticContentFileManagerImpl) contentAssets;
		CacheManager contentCache = content.getCacheManager();
		CacheManager otherContentCache = contentCache == staticCache ? downloadsCache : staticCache;
		String pr = "product-merchant" + s;
		String cr = content.getRootName() + s;
		String or = otherContentCache.getRootName() + s;

		Path dir = Files.createTempDirectory("cms-import");
		ObjectNode manifest = mapper.createObjectNode();
		manifest.put("format", "lylac-cms-export-v1");
		ArrayNode nodes = manifest.putArray("nodes");
		ArrayNode entries = manifest.putArray("entries");

		String store = productCache.getCacheName();
		node(nodes, store, List.of(), "QUIRK" + s, List.of(pr, "SKU-A", "SMALL")); // 9.4 root structure quirk
		node(nodes, store, List.of(pr), "SKU-A", List.of(pr, "SKU-A"));
		node(nodes, store, List.of(pr, "SKU-A"), "SMALL", List.of(pr, "SKU-A", "SMALL"));
		node(nodes, store, List.of(pr, "SKU-A", "SMALL"), null, null);
		node(nodes, store, List.of(pr, "SKU-A", "LARGE"), null, null);
		node(nodes, store, List.of(pr, "SKU-B"), null, null);
		node(nodes, contentCache.getCacheName(), List.of(cr, "LOGO"), null, null);
		node(nodes, contentCache.getCacheName(), List.of(s, "IMAGE", "sub", "folder"), null, null); // addFolder node
		node(nodes, otherContentCache.getCacheName(), List.of(or, "IMAGE"), null, null);

		entry(dir, entries, store, List.of(pr, "SKU-A", "SMALL"), "a.png", bytes("small"), "files/1/a.png");
		entry(dir, entries, store, List.of(pr, "SKU-A", "LARGE"), "a.png", bytes("large"), "files/2/a.png");
		entry(dir, entries, store, List.of(pr, "SKU-B"), "b.jpg", bytes("sku-node"), "files/3/b.jpg");
		entry(dir, entries, contentCache.getCacheName(), List.of(cr, "LOGO"), "logo.jpg", bytes("logo"), "files/4/logo.jpg");
		entry(dir, entries, contentCache.getCacheName(), List.of(cr, "IMAGE"), "x.jpg", bytes("img"), "files/5/x.jpg");
		entry(dir, entries, otherContentCache.getCacheName(), List.of(or, "IMAGE"), "y.jpg", bytes("other"), "files/6/y.jpg");
		Files.write(dir.resolve("manifest.json"), mapper.writeValueAsBytes(manifest));

		// the import refuses a store that is not empty unless allowed. Put one file in first, so the
		// check does not depend on other tests having run before this one in the shared store.
		InputContentFile seed = new InputContentFile();
		seed.setFileContentType(FileContentType.IMAGE);
		seed.setFileName("seed.jpg");
		seed.setMimeType("image/jpeg");
		seed.setFile(new ByteArrayInputStream(bytes("seed")));
		contentAssets.addFile(s + "SEED", Optional.empty(), seed);
		try {
			importer().run(dir, true, false);
			fail("expected the non-empty guard");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage().contains("not empty"));
		}

		CmsFilesImport.Result imported = importer().run(dir, true, true);
		assertTrue(imported.ok(), imported.toString());
		assertEquals(6, imported.entries);
		assertEquals(2, imported.viaProductManager);
		assertEquals(2, imported.viaContentManager);
		assertEquals(2, imported.viaTree);
		assertEquals(6, imported.verifiedAtPath);
		assertEquals(4, imported.verifiedThroughManager);
		assertEquals(9, imported.nodesOk);

		CmsFilesImport.Result verified = importer().run(dir, false, false);
		assertTrue(verified.ok(), verified.toString());

		// public manager reads
		assertArrayEquals(bytes("small"), productAssets.getProductImage(s, "SKU-A", "a.png").getFile().toByteArray());
		assertArrayEquals(bytes("large"),
				productAssets.getProductImage(s, "SKU-A", "a.png", ProductImageSize.LARGE).getFile().toByteArray());
		assertArrayEquals(bytes("logo"), contentAssets.getFile(s, Optional.empty(), FileContentType.LOGO, "logo.jpg").getFile().toByteArray());
		assertEquals(List.of("x.jpg"), contentAssets.getFileNames(s, Optional.empty(), FileContentType.IMAGE));
		// store isolation: another store with the same prefix sees nothing
		assertNull(productAssets.getProductImage(s + "X", "SKU-A", "a.png"));
		assertNull(contentAssets.getFile(s + "X", Optional.empty(), FileContentType.LOGO, "logo.jpg"));
		// tree-only entries and nodes
		assertArrayEquals(bytes("other"), otherContentCache.getTreeCache().getNode(CmsFqn.fromElements(List.of(or, "IMAGE"))).get("y.jpg"));
		assertTrue(contentCache.getTreeCache().exists(CmsFqn.fromElements(List.of(s, "IMAGE", "sub", "folder"))));
		assertEquals(CmsFqn.fromElements(List.of(pr, "SKU-A", "SMALL")),
				productCache.getTreeCache().getRoot().getStructure().get("QUIRK" + s));

		// a changed export file is reported, not imported
		Files.write(dir.resolve("files/6/y.jpg"), bytes("tampered"));
		CmsFilesImport.Result tampered = importer().run(dir, true, true);
		assertFalse(tampered.ok());
		assertTrue(tampered.problems.stream().anyMatch(p -> p.contains("does not match the manifest")), tampered.toString());
	}
}
