package com.salesmanager.core.business.modules.cms.impl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.infinispan.Cache;

/**
 * Tree of CMS nodes on top of a plain Infinispan {@link Cache} (Infinispan 16).
 *
 * <p>Infinispan 9.4 had the infinispan-tree module ({@code TreeCache}, {@code Node}, {@code Fqn});
 * it was removed after 9.x. The CMS file managers were written against it, so this class keeps the
 * tree operations they use, with the same results:
 * <ul>
 * <li>a node has a data map (file name to bytes) and a structure map (child name to the child's
 * absolute name);</li>
 * <li>{@link Node#addChild(CmsFqn)} registers the <em>last</em> element of the given name in the
 * structure map of the node it is called on, then creates the absolute node and any missing
 * ancestors, each registered with its real parent (this is what 9.4 {@code NodeImpl.addChild}
 * did, so a multi-element add on the root also adds the last element to the root's
 * structure);</li>
 * <li>{@link Node#getChild(CmsFqn)} checks that the absolute node exists for a name with more than
 * one element, and the structure map for a single element (9.4 {@code NodeImpl.hasChild});</li>
 * <li>{@link Node#getKeys()} and {@link Node#getChildren()} return unordered sets, like 9.4.</li>
 * </ul>
 *
 * <p>Storage layout in the cache (keys and values are String and byte[], which Infinispan 16
 * marshals without a custom schema):
 * <ul>
 * <li>{@code N:<path>} (path = {@link CmsFqn#toPath()}): the node record, an encoded list of the
 * data keys and the structure map. A node exists when its record exists;</li>
 * <li>{@code V:<length of path>:<path>:<file name>}: the bytes of one file.</li>
 * </ul>
 * Node records are changed with {@link Cache#compute}, so concurrent adds to one node do not lose
 * keys. A file's bytes are written before its key is added to the node and removed after it.
 */
public class CmsTree {

	static final String NODE_PREFIX = "N:";
	static final String VALUE_PREFIX = "V:";
	private static final int RECORD_VERSION = 1;

	private final Cache<String, byte[]> cache;

	public CmsTree(Cache<String, byte[]> cache) {
		this.cache = cache;
		createNodeInCache(CmsFqn.ROOT); // 9.4 TreeCacheImpl created the root on start
	}

	public Cache<String, byte[]> getCache() {
		return cache;
	}

	public Node getRoot() {
		return new Node(CmsFqn.ROOT);
	}

	/** The node with this absolute name, or null when it does not exist. */
	public Node getNode(CmsFqn fqn) {
		return exists(fqn) ? new Node(fqn) : null;
	}

	public boolean exists(CmsFqn fqn) {
		return cache.containsKey(nodeKey(fqn));
	}

	/**
	 * Restores a node exactly as exported (used by the one-off import of the Infinispan 9.4 data):
	 * creates the node and its ancestors and puts the given entries in its structure map.
	 */
	public Node restoreNode(CmsFqn fqn, Map<String, CmsFqn> structure) {
		createNodeInCache(fqn);
		if (!structure.isEmpty()) {
			update(fqn, r -> structure.forEach((name, child) -> r.children.put(name, child.toPath())));
		}
		return new Node(fqn);
	}

	private void createNodeInCache(CmsFqn fqn) {
		if (exists(fqn)) {
			return;
		}
		if (!fqn.isRoot()) {
			CmsFqn parent = fqn.getParent();
			if (!exists(parent)) {
				createNodeInCache(parent);
			}
			update(parent, r -> r.children.put(fqn.getLastElement(), fqn.toPath()));
		}
		cache.putIfAbsent(nodeKey(fqn), new NodeRecord().encode());
	}

	private NodeRecord record(CmsFqn fqn) {
		byte[] v = cache.get(nodeKey(fqn));
		return v == null ? null : NodeRecord.decode(v);
	}

	/** Changes a node record atomically; creates an empty record when there is none. */
	private void update(CmsFqn fqn, Consumer<NodeRecord> change) {
		cache.compute(nodeKey(fqn), (k, v) -> {
			NodeRecord r = v == null ? new NodeRecord() : NodeRecord.decode(v);
			change.accept(r);
			return r.encode();
		});
	}

	static String nodeKey(CmsFqn fqn) {
		return NODE_PREFIX + fqn.toPath();
	}

	static String valueKey(CmsFqn fqn, String key) {
		String path = fqn.toPath();
		return VALUE_PREFIX + path.length() + ":" + path + ":" + key;
	}

	/** A node of the tree; a view on the cache like the 9.4 {@code NodeImpl}. */
	public final class Node {

		private final CmsFqn fqn;

		private Node(CmsFqn fqn) {
			this.fqn = fqn;
		}

		public CmsFqn getFqn() {
			return fqn;
		}

		/** 9.4 {@code NodeImpl.getChild(Fqn)}: null when there is no such child. */
		public Node getChild(CmsFqn relative) {
			if (relative.isRoot()) {
				// not reachable from the file managers (their names are never empty)
				return this;
			}
			CmsFqn absolute = CmsFqn.fromRelative(fqn, relative);
			boolean has;
			if (relative.size() > 1) {
				has = exists(absolute);
			} else {
				NodeRecord r = record(fqn);
				has = r != null && r.children.containsKey(relative.getLastElement());
			}
			return has ? new Node(absolute) : null;
		}

		/** 9.4 {@code NodeImpl.addChild(Fqn)}. */
		public Node addChild(CmsFqn relative) {
			if (relative.isRoot()) {
				return this;
			}
			CmsFqn absolute = CmsFqn.fromRelative(fqn, relative);
			update(fqn, r -> r.children.put(relative.getLastElement(), absolute.toPath()));
			createNodeInCache(absolute);
			return new Node(absolute);
		}

		public Set<String> getKeys() {
			NodeRecord r = record(fqn);
			return r == null ? Collections.emptySet() : Collections.unmodifiableSet(new HashSet<>(r.keys));
		}

		public Set<Node> getChildren() {
			NodeRecord r = record(fqn);
			Set<Node> result = new HashSet<>();
			if (r != null) {
				for (String child : r.children.values()) {
					result.add(new Node(CmsFqn.fromPath(child)));
				}
			}
			return Collections.unmodifiableSet(result);
		}

		/** Child names and the absolute names they point to (export and tests). */
		public Map<String, CmsFqn> getStructure() {
			NodeRecord r = record(fqn);
			Map<String, CmsFqn> m = new LinkedHashMap<>();
			if (r != null) {
				r.children.forEach((name, path) -> m.put(name, CmsFqn.fromPath(path)));
			}
			return m;
		}

		public byte[] get(String key) {
			return cache.get(valueKey(fqn, key));
		}

		public void put(String key, byte[] value) {
			cache.put(valueKey(fqn, key), value);
			update(fqn, r -> r.keys.add(key));
		}

		public void remove(String key) {
			cache.computeIfPresent(nodeKey(fqn), (k, v) -> {
				NodeRecord r = NodeRecord.decode(v);
				r.keys.remove(key);
				return r.encode();
			});
			cache.remove(valueKey(fqn, key));
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof Node && ((Node) o).fqn.equals(fqn);
		}

		@Override
		public int hashCode() {
			return fqn.hashCode();
		}

		@Override
		public String toString() {
			return fqn.toString();
		}
	}

	/** Node record: data keys and structure map (child name to absolute path). */
	static final class NodeRecord {
		final Set<String> keys = new LinkedHashSet<>();
		final Map<String, String> children = new LinkedHashMap<>();

		byte[] encode() {
			try {
				ByteArrayOutputStream bos = new ByteArrayOutputStream();
				DataOutputStream out = new DataOutputStream(bos);
				out.writeInt(RECORD_VERSION);
				out.writeInt(keys.size());
				for (String k : keys) {
					writeString(out, k);
				}
				out.writeInt(children.size());
				for (Map.Entry<String, String> e : children.entrySet()) {
					writeString(out, e.getKey());
					writeString(out, e.getValue());
				}
				out.flush();
				return bos.toByteArray();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		static NodeRecord decode(byte[] bytes) {
			try {
				DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
				int version = in.readInt();
				if (version != RECORD_VERSION) {
					throw new IllegalStateException("Unknown CMS node record version " + version);
				}
				NodeRecord r = new NodeRecord();
				int n = in.readInt();
				for (int i = 0; i < n; i++) {
					r.keys.add(readString(in));
				}
				int c = in.readInt();
				for (int i = 0; i < c; i++) {
					r.children.put(readString(in), readString(in));
				}
				return r;
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}

		private static void writeString(DataOutputStream out, String s) throws IOException {
			byte[] b = s.getBytes(StandardCharsets.UTF_8);
			out.writeInt(b.length);
			out.write(b);
		}

		private static String readString(DataInputStream in) throws IOException {
			byte[] b = new byte[in.readInt()];
			in.readFully(b);
			return new String(b, StandardCharsets.UTF_8);
		}
	}
}
