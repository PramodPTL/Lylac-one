package com.salesmanager.core.business.services.storefront.article;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.salesmanager.core.business.exception.ArticleRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * An article's body: up to 100 blocks of HEADING, PARAGRAPH, LIST, IMAGE or CALLOUT (storefront
 * plan §9.4). Plain text only, so there is nothing to sanitise; the storefront shows every value as
 * text. Each block is rebuilt from the fields its type allows, so nothing else is stored.
 */
public final class ArticleBlocks {

	public static final int MAX_BLOCKS = 100;
	private static final Set<String> TYPES = Set.of("HEADING", "PARAGRAPH", "LIST", "IMAGE", "CALLOUT");
	private static final ObjectMapper JSON = JsonMapper.builder().build();
	/** A picture of the platform's own files, never another site's. */
	private static final Pattern IMAGE = Pattern.compile("^/static/[A-Za-z0-9/_.-]{1,400}$");

	private ArticleBlocks() {
	}

	private static ArticleRefusedException invalid(String message) {
		return new ArticleRefusedException(Reason.INVALID, "ARTICLE_BLOCKS", message);
	}

	/** The cleaned blocks as JSON text; refuses what the rules do not allow, naming the block. */
	public static String clean(JsonNode input) {
		if (input == null || !input.isArray() || input.isEmpty()) {
			throw invalid("An article needs at least one block.");
		}
		if (input.size() > MAX_BLOCKS) {
			throw invalid("An article can have up to " + MAX_BLOCKS + " blocks.");
		}
		ArrayNode out = JSON.createArrayNode();
		int position = 0;
		for (JsonNode block : input) {
			position++;
			String where = "Block " + position;
			String type = block.path("type").asText("").toUpperCase();
			if (!TYPES.contains(type)) {
				throw invalid(where + ": unknown block type.");
			}
			ObjectNode clean = out.addObject();
			clean.put("type", type);
			switch (type) {
				case "HEADING" -> {
					clean.put("text", text(block, "text", 160, where));
					int level = block.path("level").asInt(2);
					clean.put("level", level == 3 ? 3 : 2);
				}
				case "PARAGRAPH" -> clean.put("text", text(block, "text", 3000, where));
				case "CALLOUT" -> clean.put("text", text(block, "text", 600, where));
				case "LIST" -> {
					JsonNode items = block.path("items");
					if (!items.isArray() || items.isEmpty() || items.size() > 20) {
						throw invalid(where + ": a list has 1 to 20 items.");
					}
					ArrayNode list = clean.putArray("items");
					for (JsonNode item : items) {
						list.add(plain(item.asText(""), 300, where));
					}
					clean.put("ordered", block.path("ordered").asBoolean(false));
				}
				case "IMAGE" -> {
					String src = block.path("src").asText("").trim();
					if (!IMAGE.matcher(src).matches() || src.contains("..")) {
						throw invalid(where + ": a picture must be one of the platform's uploaded files.");
					}
					clean.put("src", src);
					clean.put("alt", text(block, "alt", 200, where));
				}
				default -> throw invalid(where + ": unknown block type.");
			}
		}
		return JSON.writeValueAsString(out);
	}

	/** Parses stored blocks; an unreadable value counts as no blocks. */
	public static JsonNode read(String json) {
		if (json == null || json.isBlank()) {
			return JSON.createArrayNode();
		}
		try {
			return JSON.readTree(json);
		} catch (RuntimeException e) {
			return JSON.createArrayNode();
		}
	}

	public static JsonNode parse(String json) {
		try {
			return JSON.readTree(json);
		} catch (RuntimeException e) {
			throw invalid("The blocks could not be read.");
		}
	}

	/** Minutes to read at about 200 words a minute, at least one. */
	public static int readingMinutes(String json) {
		int words = 0;
		for (JsonNode block : read(json)) {
			words += words(block.path("text").asText(""));
			for (JsonNode item : block.path("items")) {
				words += words(item.asText(""));
			}
		}
		return Math.max(1, Math.round(words / 200f));
	}

	private static int words(String text) {
		String trimmed = text.trim();
		return trimmed.isEmpty() ? 0 : trimmed.split("\\s+").length;
	}

	private static String text(JsonNode block, String field, int max, String where) {
		return plain(block.path(field).asText(""), max, where);
	}

	private static String plain(String value, int max, String where) {
		String clean = value.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").trim();
		if (clean.isEmpty()) {
			throw invalid(where + ": write the text.");
		}
		if (clean.length() > max) {
			throw invalid(where + ": up to " + max + " characters.");
		}
		return clean;
	}

	static List<String> types() {
		return List.copyOf(TYPES);
	}
}
