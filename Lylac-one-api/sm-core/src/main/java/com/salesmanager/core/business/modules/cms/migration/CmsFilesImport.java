package com.salesmanager.core.business.modules.cms.migration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.salesmanager.core.business.modules.cms.content.infinispan.CmsStaticContentFileManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.CacheManager;
import com.salesmanager.core.business.modules.cms.impl.CmsFqn;
import com.salesmanager.core.business.modules.cms.impl.CmsTree;
import com.salesmanager.core.business.modules.cms.product.infinispan.CmsImageFileManagerImpl;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.file.ProductImageSize;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;

/**
 * Loads an export of the Infinispan 9.4 CMS store (tools/files-migration, format
 * {@code lylac-cms-export-v1}) into the Infinispan 16 store, and verifies it.
 *
 * <p>Every node and entry goes back to the same cache and the same path it was exported from:
 * <ul>
 * <li>the nodes, with their structure maps, are restored first;</li>
 * <li>product images ({@code <product root><store>/<sku>/SMALL|LARGE}) are added through
 * {@link CmsImageFileManagerImpl#addProductImage};</li>
 * <li>content files ({@code <content root><store>/<FileContentType>}) in the cache the content
 * manager is wired to are added through {@link CmsStaticContentFileManagerImpl#addFile};</li>
 * <li>any other entry (for example in the content cache the application does not read) is put
 * at its path through {@link CmsTree}, the storage layer of both managers.</li>
 * </ul>
 * Verification reads every entry back at its path, and through the manager where the manager
 * can address it, and compares size and SHA-256 with the manifest. The structure maps of all
 * nodes are compared too. Each entry stays under its own store's path: nothing is read from or
 * written to another store's path.
 */
public class CmsFilesImport {

	private static final Logger LOGGER = LoggerFactory.getLogger(CmsFilesImport.class);

	static final String FORMAT = "lylac-cms-export-v1";

	private final Map<String, CacheManager> cachesByName = new LinkedHashMap<>();
	private final CmsImageFileManagerImpl productAssets;
	private final CmsStaticContentFileManagerImpl contentAssets;

	public CmsFilesImport(List<CacheManager> cacheManagers, CmsImageFileManagerImpl productAssets,
			CmsStaticContentFileManagerImpl contentAssets) {
		for (CacheManager c : cacheManagers) {
			cachesByName.put(c.getCacheName(), c);
		}
		this.productAssets = productAssets;
		this.contentAssets = contentAssets;
	}

	/** Counts and problems of one run. */
	public static final class Result {
		public int nodes;
		public int nodesOk;
		/** nodes whose structure map is exactly the exported one (all of them on an empty target) */
		public int nodesExact;
		public int entries;
		public int viaProductManager;
		public int viaContentManager;
		public int viaTree;
		public int verifiedAtPath;
		public int verifiedThroughManager;
		public final List<String> problems = new ArrayList<>();

		public boolean ok() {
			return problems.isEmpty() && nodesOk == nodes && verifiedAtPath == entries
					&& verifiedThroughManager == viaProductManager + viaContentManager;
		}

		@Override
		public String toString() {
			StringBuilder sb = new StringBuilder();
			sb.append("nodes: ").append(nodes).append(" (structure verified: ").append(nodesOk).append(", exactly equal: ").append(nodesExact).append(")\n");
			sb.append("entries: ").append(entries).append(" (product manager: ").append(viaProductManager)
					.append(", content manager: ").append(viaContentManager).append(", tree: ").append(viaTree).append(")\n");
			sb.append("verified at path (size + SHA-256): ").append(verifiedAtPath).append(" of ").append(entries).append('\n');
			sb.append("verified through the managers: ").append(verifiedThroughManager).append(" of ")
					.append(viaProductManager + viaContentManager).append('\n');
			sb.append("problems: ").append(problems.size()).append('\n');
			for (String p : problems) {
				sb.append("  ").append(p).append('\n');
			}
			sb.append("result: ").append(ok() ? "OK" : "FAILED").append('\n');
			return sb.toString();
		}
	}

	/**
	 * @param dir           export directory (manifest.json and files/)
	 * @param write         true: import then verify; false: verify only
	 * @param allowNonEmpty import even when a target cache already has nodes or files
	 */
	public Result run(Path dir, boolean write, boolean allowNonEmpty) throws IOException {
		JsonNode manifest = JsonMapper.builderWithJackson2Defaults().build().readTree(dir.resolve("manifest.json").toFile());
		if (!FORMAT.equals(manifest.path("format").asText())) {
			throw new IllegalArgumentException("Not a " + FORMAT + " manifest: " + dir.resolve("manifest.json"));
		}
		Result result = new Result();

		for (CacheManager c : cachesByName.values()) {
			if (c.getTreeCache() == null) {
				throw new IllegalStateException("CMS cache " + c.getCacheName() + " is not started");
			}
		}

		if (write && !allowNonEmpty) {
			for (CacheManager c : cachesByName.values()) {
				CmsTree.Node root = c.getTreeCache().getRoot();
				if (!root.getKeys().isEmpty() || !root.getStructure().isEmpty()) {
					throw new IllegalStateException("Target cache " + c.getCacheName()
							+ " is not empty; import into empty CMS locations (or set lylac.cms.import.allow-non-empty=true)");
				}
			}
		}

		// 1. nodes and their structure maps
		for (JsonNode n : manifest.path("nodes")) {
			result.nodes++;
			CacheManager c = cache(n.path("cache").asText(), result);
			if (c == null) {
				continue;
			}
			CmsFqn fqn = CmsFqn.fromElements(strings(n.path("path")));
			Map<String, CmsFqn> structure = structure(n.path("children"));
			if (write) {
				c.getTreeCache().restoreNode(fqn, structure);
			}
		}

		// 2. entries
		List<JsonNode> entries = new ArrayList<>();
		manifest.path("entries").forEach(entries::add);
		for (JsonNode e : entries) {
			result.entries++;
			CacheManager c = cache(e.path("cache").asText(), result);
			if (c == null) {
				continue;
			}
			List<String> path = strings(e.path("path"));
			String fileName = e.path("fileName").asText();
			Route route = route(c, path);
			switch (route.kind) {
			case PRODUCT: result.viaProductManager++; break;
			case CONTENT: result.viaContentManager++; break;
			default: result.viaTree++;
			}
			if (!write) {
				continue;
			}
			byte[] bytes = Files.readAllBytes(dir.resolve(e.path("file").asText()));
			if (bytes.length != e.path("size").asLong() || !sha256(bytes).equals(e.path("sha256").asText())) {
				result.problems.add("export file does not match the manifest: " + e.path("file").asText());
				continue;
			}
			try {
				switch (route.kind) {
				case PRODUCT:
					ImageContentFile image = new ImageContentFile();
					image.setFileName(fileName);
					image.setFileContentType(route.productSize == ProductImageSize.LARGE ? FileContentType.PRODUCTLG : FileContentType.PRODUCT);
					image.setFile(new ByteArrayInputStream(bytes));
					productAssets.addProductImage(productImage(route.storeCode, route.sku, fileName), image);
					break;
				case CONTENT:
					InputContentFile file = new InputContentFile();
					file.setFileName(fileName);
					file.setFileContentType(route.contentType);
					file.setFile(new ByteArrayInputStream(bytes));
					contentAssets.addFile(route.storeCode, Optional.empty(), file);
					break;
				default:
					c.getTreeCache().restoreNode(CmsFqn.fromElements(path), new HashMap<>()).put(fileName, bytes);
				}
			} catch (Exception ex) {
				result.problems.add("could not import " + e.path("cache").asText() + " " + path + " " + fileName + ": " + ex);
			}
		}

		// 3. verification
		for (JsonNode n : manifest.path("nodes")) {
			CacheManager c = cachesByName.get(n.path("cache").asText());
			if (c == null) {
				continue;
			}
			CmsFqn fqn = CmsFqn.fromElements(strings(n.path("path")));
			CmsTree.Node node = c.getTreeCache().getNode(fqn);
			if (node == null) {
				result.problems.add("missing node " + n.path("cache").asText() + " " + fqn);
			} else if (!node.getStructure().entrySet().containsAll(structure(n.path("children")).entrySet())) {
				// every exported child entry must be there (an empty target ends up with exactly these)
				result.problems.add("structure differs for " + n.path("cache").asText() + " " + fqn + ": " + node.getStructure().keySet());
			} else {
				result.nodesOk++;
				if (node.getStructure().equals(structure(n.path("children")))) {
					result.nodesExact++;
				}
			}
		}
		for (JsonNode e : entries) {
			CacheManager c = cachesByName.get(e.path("cache").asText());
			if (c == null) {
				continue;
			}
			List<String> path = strings(e.path("path"));
			String fileName = e.path("fileName").asText();
			String expected = e.path("sha256").asText();
			long size = e.path("size").asLong();
			String where = e.path("cache").asText() + " " + path + " " + fileName;

			CmsTree.Node node = c.getTreeCache().getNode(CmsFqn.fromElements(path));
			byte[] atPath = node == null ? null : node.get(fileName);
			if (atPath != null && node.getKeys().contains(fileName) && atPath.length == size && sha256(atPath).equals(expected)) {
				result.verifiedAtPath++;
			} else {
				result.problems.add("at path: " + (atPath == null ? "missing " : "different ") + where);
			}

			Route route = route(c, path);
			if (route.kind == Kind.TREE) {
				continue;
			}
			try {
				OutputContentFile out = route.kind == Kind.PRODUCT
						? productAssets.getProductImage(route.storeCode, route.sku, fileName, route.productSize)
						: contentAssets.getFile(route.storeCode, Optional.empty(), route.contentType, fileName);
				byte[] read = out == null ? null : out.getFile().toByteArray();
				if (read != null && read.length == size && sha256(read).equals(expected)) {
					result.verifiedThroughManager++;
				} else {
					result.problems.add("through manager: " + (read == null ? "missing " : "different ") + where);
				}
			} catch (Exception ex) {
				result.problems.add("through manager: " + where + ": " + ex);
			}
		}

		LOGGER.info("CMS files {} of {}:\n{}", write ? "import" : "verification", dir, result);
		return result;
	}

	private CacheManager cache(String name, Result result) {
		CacheManager c = cachesByName.get(name);
		if (c == null) {
			result.problems.add("unknown cache " + name);
		}
		return c;
	}

	enum Kind { PRODUCT, CONTENT, TREE }

	static final class Route {
		Kind kind = Kind.TREE;
		String storeCode;
		String sku;
		ProductImageSize productSize;
		FileContentType contentType;
	}

	/**
	 * Decides whether a manager can address an entry: the manager's own node path for the derived
	 * store code, sku/size or content type must be exactly the exported path.
	 */
	Route route(CacheManager cache, List<String> path) {
		Route r = new Route();
		if (path.isEmpty()) {
			return r;
		}
		if (productAssets.getCacheManager() == cache && path.size() == 3
				&& path.get(0).startsWith(productAssets.getRootName())
				&& ("SMALL".equals(path.get(2)) || "LARGE".equals(path.get(2)))) {
			String store = path.get(0).substring(productAssets.getRootName().length());
			// CmsImageFileManagerImpl: root + store + "/" + sku + "/" + SMALL|LARGE
			if (CmsFqn.fromString(productAssets.getRootName() + store + "/" + path.get(1) + "/" + path.get(2)).getElements().equals(path)) {
				r.kind = Kind.PRODUCT;
				r.storeCode = store;
				r.sku = path.get(1);
				r.productSize = ProductImageSize.valueOf(path.get(2));
			}
			return r;
		}
		if (contentAssets.getCacheManager() == cache && path.size() == 2
				&& path.get(0).startsWith(contentAssets.getRootName())) {
			FileContentType type = Arrays.stream(FileContentType.values()).filter(t -> t.name().equals(path.get(1))).findFirst().orElse(null);
			String store = path.get(0).substring(contentAssets.getRootName().length());
			// CmsStaticContentFileManagerImpl: root + store + "/" + type
			if (type != null && CmsFqn.fromString(contentAssets.getRootName() + store + "/" + type.name()).getElements().equals(path)) {
				r.kind = Kind.CONTENT;
				r.storeCode = store;
				r.contentType = type;
			}
		}
		return r;
	}

	private static ProductImage productImage(String storeCode, String sku, String name) {
		MerchantStore store = new MerchantStore();
		store.setCode(storeCode);
		Product product = new Product();
		product.setSku(sku);
		product.setMerchantStore(store);
		ProductImage image = new ProductImage();
		image.setProduct(product);
		image.setProductImage(name);
		return image;
	}

	private static List<String> strings(JsonNode array) {
		List<String> l = new ArrayList<>();
		array.forEach(x -> l.add(x.asText()));
		return l;
	}

	private static Map<String, CmsFqn> structure(JsonNode children) {
		Map<String, CmsFqn> m = new LinkedHashMap<>();
		children.forEach(ch -> m.put(ch.path("name").asText(), CmsFqn.fromElements(strings(ch.path("path")))));
		return m;
	}

	static String sha256(byte[] bytes) {
		try {
			byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
			StringBuilder sb = new StringBuilder();
			for (byte b : d) {
				sb.append(String.format("%02x", b & 0xff));
			}
			return sb.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
