package com.salesmanager.core.business.services.storefront.review;

import java.util.regex.Pattern;

import com.salesmanager.core.business.exception.ReviewRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;

/**
 * The rules for a review's words (storefront plan §9.3): plain text up to 1,000 characters, with no
 * web address, e-mail address or phone number, so a review cannot carry an advert or someone's
 * contact details. A pharmacy's reply keeps the length rule only.
 */
public final class ReviewText {

	public static final int MAX_LENGTH = 1000;

	/** A link, or a bare domain with a lower-case ending ("worked.In two days" is a sentence, not a site). */
	private static final Pattern WEB = Pattern.compile(
			"(?i:https?://|www\\.)|\\b[A-Za-z0-9-]+\\.(com|in|net|org|co|io|info|biz|me|app|xyz|shop|online|site)\\b");
	private static final Pattern EMAIL = Pattern.compile("(?i)[a-z0-9._%+-]+\\s*(@|\\(at\\)|\\[at\\])\\s*[a-z0-9.-]+\\.[a-z]{2,}");
	/** Ten or more digits, allowing spaces, dots, dashes and brackets between them; a date has eight. */
	private static final Pattern PHONE = Pattern.compile("\\+?\\d(?:[\\s().-]*\\d){9,}");
	private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\n\\t]]");

	private ReviewText() {
	}

	/** The cleaned text of a review, or null when empty. Refuses what the rules do not allow. */
	public static String review(String text) {
		String clean = clean(text);
		if (clean == null) {
			return null;
		}
		if (WEB.matcher(clean).find()) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_TEXT_LINK", "A review cannot contain a web address.");
		}
		if (EMAIL.matcher(clean).find()) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_TEXT_EMAIL", "A review cannot contain an e-mail address.");
		}
		if (PHONE.matcher(clean).find()) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_TEXT_PHONE", "A review cannot contain a phone number.");
		}
		return clean;
	}

	/** A pharmacy's reply: plain text up to 1,000 characters, not empty. */
	public static String reply(String text) {
		String clean = clean(text);
		if (clean == null) {
			throw new ReviewRefusedException(Reason.INVALID, "REPLY_EMPTY", "Write a reply.");
		}
		return clean;
	}

	/** A report's reason: up to 300 characters, not empty. */
	public static String reason(String text) {
		String clean = text == null ? null : CONTROL.matcher(text).replaceAll("").trim();
		if (clean == null || clean.isEmpty()) {
			throw new ReviewRefusedException(Reason.INVALID, "REASON_EMPTY", "Give a reason.");
		}
		if (clean.length() > 300) {
			throw new ReviewRefusedException(Reason.INVALID, "REASON_TOO_LONG", "A reason can be up to 300 characters.");
		}
		return clean;
	}

	private static String clean(String text) {
		if (text == null) {
			return null;
		}
		String clean = CONTROL.matcher(text).replaceAll("").trim();
		if (clean.isEmpty()) {
			return null;
		}
		if (clean.length() > MAX_LENGTH) {
			throw new ReviewRefusedException(Reason.INVALID, "REVIEW_TEXT_TOO_LONG",
					"A review can be up to " + MAX_LENGTH + " characters.");
		}
		return clean;
	}
}
