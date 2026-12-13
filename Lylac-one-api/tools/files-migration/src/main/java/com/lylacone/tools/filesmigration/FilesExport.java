package com.lylacone.tools.filesmigration;

import java.io.IOException;
import java.io.Writer;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.infinispan.Cache;
import org.infinispan.atomic.AtomicMapLookup;
import org.infinispan.configuration.cache.Configuration;
import org.infinispan.configuration.cache.ConfigurationBuilder;
import org.infinispan.manager.DefaultCacheManager;
import org.infinispan.tree.Fqn;
import org.infinispan.tree.TreeCacheFactory;
import org.infinispan.tree.impl.NodeKey;

/**
 * One-off export of the Lylac One / Shopizer CMS store written by Infinispan 9.4 (infinispan-tree)
 * to a neutral layout that the Infinispan 16 application can import (B3c).
 *
 * <p>Input: the CMS locations of the application ({@code config.cms.store.location}, default
 * {@code ./files/store}, holding StoreRepository.dat and DownlaodRepository.dat, and
 * {@code config.cms.files.location}, default {@code ./files/repos}, holding FilesRepository.dat).
 * The tool never opens these files: it copies them to {@code <out>/.work} and opens the copies.
 *
 * <p>Output in {@code <out>} (must be empty or absent):
 * <ul>
 * <li>{@code files/<cache>/<path elements>/<file name>}: one plain file per stored entry
 * (names percent-encoded where the file system would not accept them; the manifest has the
 * exact values);</li>
 * <li>{@code manifest.json}: every node (with its child structure) and every entry with cache,
 * path, root, merchant, file name, content type, size, SHA-256 and the file in the tree;</li>
 * <li>{@code checksums.sha256}: the same hashes in {@code sha256sum -c} format.</li>
 * </ul>
 *
 * <p>Exit code 0 when every entry was exported, 2 on unexpected data (non-byte[] values,
 * non-String keys), 1 on usage or I/O errors.
 */
public final class FilesExport {

	static final String FORMAT = "lylac-cms-export-v1";

	/** Named caches of the application (CacheManagerImpl subclasses) and their location. */
	static final String[][] CACHES = {
			{ "StoreRepository", "store" },
			{ "DownlaodRepository", "store" },
			{ "FilesRepository", "files" } };

	/** Root names configured in shopizer-core-cms.xml; the merchant code follows the root. */
	static final String[] ROOTS = { "product-merchant", "store-merchant", "product-file" };

	private FilesExport() {
	}

	public static void main(String[] args) {
		try {
			System.exit(run(args));
		} catch (Exception e) {
			e.printStackTrace();
			System.exit(1);
		}
	}

	static int run(String[] args) throws Exception {
		Map<String, String> opts = parse(args);
		if (opts == null || !opts.containsKey("out")
				|| !(opts.containsKey("source") || (opts.containsKey("store-location") && opts.containsKey("files-location")))) {
			System.err.println("Usage: java -jar files-export.jar --source <files dir> --out <empty dir>");
			System.err.println("   or: java -jar files-export.jar --store-location <dir> --files-location <dir> --out <empty dir>");
			System.err.println("  <files dir> contains store/StoreRepository.dat, store/DownlaodRepository.dat, repos/FilesRepository.dat");
			return 1;
		}
		Path storeLocation = Paths.get(opts.getOrDefault("store-location", opts.get("source") + "/store")).toAbsolutePath().normalize();
		Path filesLocation = Paths.get(opts.getOrDefault("files-location", opts.get("source") + "/repos")).toAbsolutePath().normalize();
		Path out = Paths.get(opts.get("out")).toAbsolutePath().normalize();

		if (Files.exists(out)) {
			try (var s = Files.list(out)) {
				if (s.findAny().isPresent()) {
					System.err.println("Output directory is not empty: " + out);
					return 1;
				}
			}
		}
		if (out.startsWith(storeLocation) || out.startsWith(filesLocation)) {
			System.err.println("Output directory must not be inside the source locations");
			return 1;
		}
		Files.createDirectories(out);

		// 1. copy the store files; the originals are only read, never opened by Infinispan
		Path work = out.resolve(".work");
		Map<String, Path> sourceFiles = new LinkedHashMap<>();
		Map<String, String> sourceHashBefore = new LinkedHashMap<>();
		for (String[] c : CACHES) {
			Path loc = c[1].equals("store") ? storeLocation : filesLocation;
			Path dat = loc.resolve(c[0] + ".dat");
			if (Files.isRegularFile(dat)) {
				sourceFiles.put(c[0], dat);
				sourceHashBefore.put(c[0], sha256(Files.readAllBytes(dat)));
				Path copyDir = work.resolve(c[1]);
				Files.createDirectories(copyDir);
				Files.copy(dat, copyDir.resolve(c[0] + ".dat"), StandardCopyOption.COPY_ATTRIBUTES);
			}
		}

		List<String> nodesJson = new ArrayList<>();
		List<String> entriesJson = new ArrayList<>();
		List<String> cachesJson = new ArrayList<>();
		StringBuilder checksums = new StringBuilder();
		Set<String> usedPathsLower = new HashSet<>();
		int errors = 0;
		int totalNodes = 0;
		int totalEntries = 0;
		long totalBytes = 0;

		DefaultCacheManager manager = new DefaultCacheManager();
		try {
			for (String[] c : CACHES) {
				String cacheName = c[0];
				if (!sourceFiles.containsKey(cacheName)) {
					cachesJson.add("{\"cache\":" + q(cacheName) + ",\"present\":false,\"nodes\":0,\"entries\":0,\"bytes\":0}");
					System.out.println(cacheName + ": no store file, skipped");
					continue;
				}
				// Same store type and options as CacheManagerImpl used with Infinispan 9.4, opened on
				// the copy; preload so that every stored key is in memory before it is listed.
				Configuration config = new ConfigurationBuilder()
						.persistence().passivation(false)
						.addSingleFileStore()
						.segmented(false)
						.location(work.resolve(c[1]).toString())
						.preload(true).shared(false)
						.invocationBatching().enable()
						.build();
				manager.defineConfiguration(cacheName, config);
				@SuppressWarnings("unchecked")
				Cache<Object, Object> cache = (Cache<Object, Object>) (Cache<?, ?>) manager.getCache(cacheName);
				new TreeCacheFactory().createTreeCache(cache); // creates the root node like the application did

				// every node that has a data or structure map
				TreeMap<String, Fqn> fqns = new TreeMap<>();
				for (Object key : cache.keySet()) {
					if (key instanceof NodeKey) {
						Fqn f = ((NodeKey) key).getFqn();
						fqns.put(f.toString(), f);
					} else {
						System.err.println(cacheName + ": unexpected key type " + key.getClass().getName());
						errors++;
					}
				}

				// sanity: everything reachable from the root is in the key set
				Set<Fqn> reachable = new HashSet<>();
				Deque<Fqn> todo = new ArrayDeque<>();
				todo.add(Fqn.ROOT);
				while (!todo.isEmpty()) {
					Fqn f = todo.poll();
					if (!reachable.add(f)) {
						continue;
					}
					Map<Object, Object> s = AtomicMapLookup.getAtomicMap(cache, new NodeKey(f, NodeKey.Type.STRUCTURE), false);
					if (s != null) {
						for (Object v : s.values()) {
							todo.add((Fqn) v);
						}
					}
				}
				for (Fqn f : reachable) {
					if (!fqns.containsKey(f.toString())) {
						System.err.println(cacheName + ": node reachable from the root but not listed: " + f);
						errors++;
					}
				}

				int cacheNodes = 0;
				int cacheEntries = 0;
				long cacheBytes = 0;
				for (Fqn f : fqns.values()) {
					Map<Object, Object> data = AtomicMapLookup.getAtomicMap(cache, new NodeKey(f, NodeKey.Type.DATA), false);
					Map<Object, Object> structure = AtomicMapLookup.getAtomicMap(cache, new NodeKey(f, NodeKey.Type.STRUCTURE), false);
					List<String> path = elements(f);

					StringBuilder children = new StringBuilder("[");
					if (structure != null) {
						TreeMap<String, Fqn> sorted = new TreeMap<>();
						for (Map.Entry<Object, Object> e : structure.entrySet()) {
							if (!(e.getKey() instanceof String) || !(e.getValue() instanceof Fqn)) {
								System.err.println(cacheName + " " + f + ": unexpected structure entry " + e);
								errors++;
								continue;
							}
							sorted.put((String) e.getKey(), (Fqn) e.getValue());
						}
						for (Map.Entry<String, Fqn> e : sorted.entrySet()) {
							if (children.length() > 1) {
								children.append(',');
							}
							children.append("{\"name\":").append(q(e.getKey())).append(",\"path\":").append(arr(elements(e.getValue()))).append('}');
						}
					}
					children.append(']');
					nodesJson.add("{\"cache\":" + q(cacheName) + ",\"path\":" + arr(path)
							+ ",\"hasData\":" + (data != null) + ",\"hasStructure\":" + (structure != null)
							+ ",\"children\":" + children + "}");
					cacheNodes++;

					if (data == null) {
						continue;
					}
					TreeMap<String, Object> sortedData = new TreeMap<>();
					for (Map.Entry<Object, Object> e : data.entrySet()) {
						if (!(e.getKey() instanceof String)) {
							System.err.println(cacheName + " " + f + ": non-String key " + e.getKey());
							errors++;
							continue;
						}
						sortedData.put((String) e.getKey(), e.getValue());
					}
					for (Map.Entry<String, Object> e : sortedData.entrySet()) {
						String fileName = e.getKey();
						if (!(e.getValue() instanceof byte[])) {
							System.err.println(cacheName + " " + f + " " + fileName + ": value is not byte[] but "
									+ (e.getValue() == null ? "null" : e.getValue().getClass().getName()));
							errors++;
							continue;
						}
						byte[] bytes = (byte[]) e.getValue();
						String rel = blobPath(cacheName, path, fileName, usedPathsLower);
						Path target = out.resolve(rel);
						Files.createDirectories(target.getParent());
						Files.write(target, bytes);
						String sha = sha256(bytes);
						String root = null;
						String merchant = null;
						if (!path.isEmpty()) {
							for (String r : ROOTS) {
								if (path.get(0).startsWith(r)) {
									root = r;
									merchant = path.get(0).substring(r.length());
									break;
								}
							}
						}
						entriesJson.add("{\"cache\":" + q(cacheName) + ",\"path\":" + arr(path)
								+ ",\"root\":" + q(root) + ",\"merchant\":" + q(merchant)
								+ ",\"fileName\":" + q(fileName)
								+ ",\"contentType\":" + q(URLConnection.getFileNameMap().getContentTypeFor(fileName))
								+ ",\"size\":" + bytes.length + ",\"sha256\":" + q(sha) + ",\"file\":" + q(rel) + "}");
						checksums.append(sha).append("  ").append(rel).append('\n');
						cacheEntries++;
						cacheBytes += bytes.length;
					}
				}
				cachesJson.add("{\"cache\":" + q(cacheName) + ",\"present\":true,\"nodes\":" + cacheNodes
						+ ",\"entries\":" + cacheEntries + ",\"bytes\":" + cacheBytes + "}");
				System.out.println(cacheName + ": " + cacheNodes + " nodes, " + cacheEntries + " entries, " + cacheBytes + " bytes");
				totalNodes += cacheNodes;
				totalEntries += cacheEntries;
				totalBytes += cacheBytes;
			}
		} finally {
			manager.stop();
		}

		// the originals must be unchanged
		for (Map.Entry<String, Path> e : sourceFiles.entrySet()) {
			String after = sha256(Files.readAllBytes(e.getValue()));
			if (!after.equals(sourceHashBefore.get(e.getKey()))) {
				System.err.println("Source file changed during the export: " + e.getValue());
				errors++;
			}
		}

		StringBuilder sources = new StringBuilder("[");
		for (Map.Entry<String, Path> e : sourceFiles.entrySet()) {
			if (sources.length() > 1) {
				sources.append(',');
			}
			sources.append("{\"cache\":").append(q(e.getKey())).append(",\"file\":").append(q(e.getValue().toString()))
					.append(",\"sha256\":").append(q(sourceHashBefore.get(e.getKey()))).append('}');
		}
		sources.append(']');

		try (Writer w = Files.newBufferedWriter(out.resolve("manifest.json"), StandardCharsets.UTF_8)) {
			w.write("{\n\"format\":" + q(FORMAT) + ",\n\"createdAt\":" + q(Instant.now().toString())
					+ ",\n\"infinispan\":\"9.4.18.Final\""
					+ ",\n\"sources\":" + sources
					+ ",\n\"caches\":[\n" + String.join(",\n", cachesJson) + "\n]"
					+ ",\n\"totals\":{\"nodes\":" + totalNodes + ",\"entries\":" + totalEntries + ",\"bytes\":" + totalBytes + "}"
					+ ",\n\"nodes\":[\n" + String.join(",\n", nodesJson) + "\n]"
					+ ",\n\"entries\":[\n" + String.join(",\n", entriesJson) + "\n]\n}\n");
		}
		Files.write(out.resolve("checksums.sha256"), checksums.toString().getBytes(StandardCharsets.UTF_8));
		deleteTree(work);

		System.out.println("Total: " + totalNodes + " nodes, " + totalEntries + " entries, " + totalBytes + " bytes, "
				+ errors + " errors. Output: " + out);
		return errors == 0 ? 0 : 2;
	}

	private static Map<String, String> parse(String[] args) {
		Map<String, String> m = new LinkedHashMap<>();
		for (int i = 0; i < args.length; i++) {
			if (!args[i].startsWith("--") || i + 1 >= args.length) {
				return null;
			}
			m.put(args[i].substring(2), args[++i]);
		}
		return m;
	}

	private static List<String> elements(Fqn f) {
		List<String> l = new ArrayList<>();
		for (Object o : f.peekElements()) {
			l.add(String.valueOf(o));
		}
		return l;
	}

	/** Relative path of the plain file for one entry; unique also on case-insensitive file systems. */
	static String blobPath(String cache, List<String> path, String fileName, Set<String> usedLower) {
		StringBuilder sb = new StringBuilder("files/").append(encode(cache));
		for (String e : path) {
			sb.append('/').append(encode(e));
		}
		String dir = sb.toString();
		String name = encode(fileName);
		String rel = dir + "/" + name;
		int n = 1;
		while (!usedLower.add(rel.toLowerCase(Locale.ROOT))) {
			rel = dir + "/" + name + "~" + (n++);
		}
		return rel;
	}

	private static final Set<String> RESERVED = Set.of("CON", "PRN", "AUX", "NUL",
			"COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
			"LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9");

	/** Percent-encodes everything except letters, digits, '.', '_' and '-'; safe on Windows. */
	static String encode(String s) {
		if (s.isEmpty()) {
			return "%";
		}
		StringBuilder sb = new StringBuilder();
		for (byte b : s.getBytes(StandardCharsets.UTF_8)) {
			char ch = (char) (b & 0xff);
			if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '.' || ch == '_' || ch == '-') {
				sb.append(ch);
			} else {
				sb.append('%').append(String.format("%02X", b & 0xff));
			}
		}
		String r = sb.toString();
		if (r.endsWith(".")) { // also covers "." and ".."
			r = r.substring(0, r.length() - 1) + "%2E";
		}
		String base = r.contains(".") ? r.substring(0, r.indexOf('.')) : r;
		if (RESERVED.contains(base.toUpperCase(Locale.ROOT))) {
			r = String.format("%%%02X", (int) r.charAt(0)) + r.substring(1);
		}
		return r;
	}

	static String sha256(byte[] bytes) throws Exception {
		byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
		StringBuilder sb = new StringBuilder();
		for (byte b : d) {
			sb.append(String.format("%02x", b & 0xff));
		}
		return sb.toString();
	}

	private static String arr(List<String> l) {
		StringBuilder sb = new StringBuilder("[");
		for (int i = 0; i < l.size(); i++) {
			if (i > 0) {
				sb.append(',');
			}
			sb.append(q(l.get(i)));
		}
		return sb.append(']').toString();
	}

	/** JSON string literal (or null). */
	static String q(String s) {
		if (s == null) {
			return "null";
		}
		StringBuilder sb = new StringBuilder("\"");
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			switch (c) {
			case '"': sb.append("\\\""); break;
			case '\\': sb.append("\\\\"); break;
			case '\n': sb.append("\\n"); break;
			case '\r': sb.append("\\r"); break;
			case '\t': sb.append("\\t"); break;
			default:
				if (c < 0x20) {
					sb.append(String.format("\\u%04x", (int) c));
				} else {
					sb.append(c);
				}
			}
		}
		return sb.append('"').toString();
	}

	private static void deleteTree(Path p) throws IOException {
		if (!Files.exists(p)) {
			return;
		}
		try (var walk = Files.walk(p)) {
			walk.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(x -> {
				try {
					Files.delete(x);
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			});
		}
	}
}
