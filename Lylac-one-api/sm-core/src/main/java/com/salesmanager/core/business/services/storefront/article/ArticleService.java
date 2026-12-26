package com.salesmanager.core.business.services.storefront.article;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.salesmanager.core.business.exception.ArticleRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.business.repositories.storefront.article.ArticleRepository;
import com.salesmanager.core.business.repositories.storefront.article.MedicalReviewerRepository;
import com.salesmanager.core.model.storefront.article.Article;
import com.salesmanager.core.model.storefront.article.Article.Status;
import com.salesmanager.core.model.storefront.article.MedicalReviewer;

import tools.jackson.databind.JsonNode;

/**
 * Lylac-One's health article library and its review workflow (storefront plan R5, §9.4; ADR 0047).
 * DRAFT, submit to IN_REVIEW, a checked reviewer approves to PUBLISHED or asks for changes back to
 * DRAFT; PUBLISHED can be ARCHIVED and an archived one reopened as a DRAFT. The admin who wrote an
 * article cannot approve it, nor can a reviewer of the same name as the author. A published
 * article's changes wait in its working copy until approved. Twelve months after review an article
 * is due again; after eighteen it is hidden.
 */
@Service
public class ArticleService {

	public static final Duration DUE = Duration.ofDays(365);
	public static final Duration HIDDEN_AFTER = Duration.ofDays(548);
	private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

	private final ArticleRepository articles;
	private final MedicalReviewerRepository reviewers;

	public ArticleService(ArticleRepository articles, MedicalReviewerRepository reviewers) {
		this.articles = articles;
		this.reviewers = reviewers;
	}

	private static ArticleRefusedException notFound() {
		return new ArticleRefusedException(Reason.NOT_FOUND, "ARTICLE_NOT_FOUND", "Article not found.");
	}

	private static ArticleRefusedException conflict(String code, String message) {
		return new ArticleRefusedException(Reason.CONFLICT, code, message);
	}

	private static ArticleRefusedException invalid(String code, String message) {
		return new ArticleRefusedException(Reason.INVALID, code, message);
	}

	public static Instant liveSince(Instant now) {
		return now.minus(HIDDEN_AFTER);
	}

	// ----- public -----

	@Transactional(readOnly = true)
	public Optional<Article> live(String slug) {
		return articles.findLive(slug, liveSince(Instant.now()));
	}

	@Transactional(readOnly = true)
	public Page<Article> live(String category, int page, int count) {
		PageRequest request = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, count), 50));
		Instant since = liveSince(Instant.now());
		return category == null || category.isBlank() ? articles.findLive(since, request)
				: articles.findLiveInCategory(category.trim(), since, request);
	}

	/** Live library articles among these ids, in the order given; others are left out. */
	@Transactional(readOnly = true)
	public List<Article> liveByIds(List<Long> ids) {
		if (ids.isEmpty()) {
			return List.of();
		}
		List<Article> found = articles.findLiveByIds(ids, liveSince(Instant.now()));
		return ids.stream().flatMap(id -> found.stream().filter(a -> a.getId().equals(id))).distinct().toList();
	}

	@Transactional(readOnly = true)
	public boolean allLive(Collection<Long> ids) {
		return ids.isEmpty() || articles.findLiveByIds(ids, liveSince(Instant.now())).size() == ids.stream().distinct().count();
	}

	// ----- the library's editors (platform) -----

	@Transactional(readOnly = true)
	public Page<Article> library(Status status, int page, int count) {
		PageRequest request = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, count), 50));
		return status == null ? articles.findByMerchantIdIsNullOrderByUpdatedAtDesc(request)
				: articles.findByMerchantIdIsNullAndStatusOrderByUpdatedAtDesc(status, request);
	}

	@Transactional(readOnly = true)
	public Article libraryArticle(Long id) {
		return articles.findById(id).filter(a -> a.getMerchantId() == null).orElseThrow(ArticleService::notFound);
	}

	public record Draft(String slug, String title, String summary, String category, String coverImage, JsonNode blocks,
			String authorName, String metaTitle, String metaDescription) {
	}

	private static String required(String value, int max, String field) {
		String clean = value == null ? "" : value.trim();
		if (clean.isEmpty()) {
			throw invalid("ARTICLE_FIELD", "Write the " + field + ".");
		}
		if (clean.length() > max) {
			throw invalid("ARTICLE_FIELD", "The " + field + " can be up to " + max + " characters.");
		}
		return clean;
	}

	private static String optional(String value, int max, String field) {
		String clean = value == null ? "" : value.trim();
		if (clean.length() > max) {
			throw invalid("ARTICLE_FIELD", "The " + field + " can be up to " + max + " characters.");
		}
		return clean.isEmpty() ? null : clean;
	}

	private static String cover(String value) {
		String clean = optional(value, 500, "cover picture");
		if (clean != null && (!clean.startsWith("/static/") || clean.contains(".."))) {
			throw invalid("ARTICLE_FIELD", "The cover must be one of the platform's uploaded files.");
		}
		return clean;
	}

	@Transactional
	public Article create(Draft draft, Long userId) {
		String slug = required(draft.slug(), 120, "address").toLowerCase();
		if (!SLUG.matcher(slug).matches()) {
			throw invalid("ARTICLE_SLUG", "The address uses lower-case letters, digits and single hyphens.");
		}
		if (articles.findByMerchantIdIsNullAndSlug(slug).isPresent()) {
			throw conflict("ARTICLE_SLUG_TAKEN", "Another article has this address.");
		}
		Article article = new Article();
		article.setSlug(slug);
		apply(article, draft, false);
		article.setCreatedBy(userId);
		article.setCreatedAt(Instant.now());
		article.setUpdatedAt(Instant.now());
		try {
			return articles.saveAndFlush(article);
		} catch (DataIntegrityViolationException raced) {
			throw conflict("ARTICLE_SLUG_TAKEN", "Another article has this address.");
		}
	}

	private static void apply(Article article, Draft draft, boolean workingCopy) {
		String title = required(draft.title(), 160, "title");
		String summary = required(draft.summary(), 300, "summary");
		String blocks = ArticleBlocks.clean(draft.blocks());
		if (workingCopy) {
			article.setDraftTitle(title);
			article.setDraftSummary(summary);
			article.setDraftBlocks(blocks);
			article.setDraftStatus(Status.DRAFT);
		} else {
			article.setTitle(title);
			article.setSummary(summary);
			article.setBlocks(blocks);
		}
		article.setCategory(required(draft.category(), 60, "category"));
		article.setCoverImage(cover(draft.coverImage()));
		article.setAuthorName(required(draft.authorName(), 120, "author's name"));
		article.setMetaTitle(optional(draft.metaTitle(), 70, "search title"));
		article.setMetaDescription(optional(draft.metaDescription(), 160, "search description"));
	}

	/**
	 * Saves a change. A draft or archived article changes directly; an article in review must be sent
	 * back first; a published one keeps its public text and the change goes to the working copy.
	 */
	@Transactional
	public Article update(Long id, Draft draft) {
		Article article = libraryArticle(id);
		switch (article.getStatus()) {
			case IN_REVIEW -> throw conflict("ARTICLE_IN_REVIEW", "The article is with the reviewer; ask for it back first.");
			case PUBLISHED -> {
				if (article.getDraftStatus() == Status.IN_REVIEW) {
					throw conflict("ARTICLE_IN_REVIEW", "The changes are with the reviewer.");
				}
				apply(article, draft, true);
			}
			default -> apply(article, draft, false);
		}
		article.setUpdatedAt(Instant.now());
		return articles.save(article);
	}

	@Transactional
	public Article submit(Long id) {
		Article article = libraryArticle(id);
		if (article.getStatus() == Status.DRAFT) {
			article.setStatus(Status.IN_REVIEW);
		} else if (article.getStatus() == Status.PUBLISHED && article.getDraftStatus() == Status.DRAFT) {
			article.setDraftStatus(Status.IN_REVIEW);
		} else {
			throw conflict("ARTICLE_STATE", "Only a draft, or a published article's changes, can be sent for review.");
		}
		article.setUpdatedAt(Instant.now());
		return articles.save(article);
	}

	/**
	 * A checked, active reviewer approves. The admin who wrote it cannot approve it, and the reviewer
	 * cannot be the author (409).
	 */
	@Transactional
	public Article approve(Long id, Long reviewerId, Long approvingUserId) {
		Article article = libraryArticle(id);
		boolean copy = article.getStatus() == Status.PUBLISHED && article.getDraftStatus() == Status.IN_REVIEW;
		if (article.getStatus() != Status.IN_REVIEW && !copy) {
			throw conflict("ARTICLE_STATE", "Only an article in review can be approved.");
		}
		MedicalReviewer reviewer = reviewerId == null ? null : reviewers.findById(reviewerId).orElse(null);
		if (reviewer == null || !reviewer.isActive() || reviewer.getVerifiedAt() == null) {
			throw invalid("ARTICLE_REVIEWER", "Choose an active reviewer whose registration Lylac-One has checked.");
		}
		if ((approvingUserId != null && approvingUserId.equals(article.getCreatedBy()))
				|| reviewer.getName().trim().equalsIgnoreCase(article.getAuthorName().trim())) {
			throw conflict("ARTICLE_SELF_REVIEW", "The author cannot approve their own article.");
		}
		Instant now = Instant.now();
		if (copy) {
			article.setTitle(article.getDraftTitle());
			article.setSummary(article.getDraftSummary());
			article.setBlocks(article.getDraftBlocks());
			article.setDraftTitle(null);
			article.setDraftSummary(null);
			article.setDraftBlocks(null);
			article.setDraftStatus(null);
		} else {
			article.setStatus(Status.PUBLISHED);
			article.setPublishedAt(now);
		}
		article.setReviewerId(reviewer.getId());
		article.setReviewedAt(now);
		article.setReviewNote(null);
		article.setUpdatedAt(now);
		return articles.save(article);
	}

	@Transactional
	public Article reject(Long id, String note) {
		Article article = libraryArticle(id);
		String clean = required(note, 500, "note for the author");
		if (article.getStatus() == Status.IN_REVIEW) {
			article.setStatus(Status.DRAFT);
		} else if (article.getStatus() == Status.PUBLISHED && article.getDraftStatus() == Status.IN_REVIEW) {
			article.setDraftStatus(Status.DRAFT);
		} else {
			throw conflict("ARTICLE_STATE", "Only an article in review can be sent back.");
		}
		article.setReviewNote(clean);
		article.setUpdatedAt(Instant.now());
		return articles.save(article);
	}

	@Transactional
	public Article archive(Long id) {
		Article article = libraryArticle(id);
		if (article.getStatus() != Status.PUBLISHED) {
			throw conflict("ARTICLE_STATE", "Only a published article can be archived.");
		}
		article.setStatus(Status.ARCHIVED);
		article.setUpdatedAt(Instant.now());
		return articles.save(article);
	}

	@Transactional
	public Article reopen(Long id) {
		Article article = libraryArticle(id);
		if (article.getStatus() != Status.ARCHIVED) {
			throw conflict("ARTICLE_STATE", "Only an archived article can be reopened.");
		}
		article.setStatus(Status.DRAFT);
		article.setUpdatedAt(Instant.now());
		return articles.save(article);
	}

	// ----- reviewers (platform) -----

	@Transactional(readOnly = true)
	public List<MedicalReviewer> reviewers() {
		return reviewers.findAllByOrderByNameAsc();
	}

	@Transactional(readOnly = true)
	public Optional<MedicalReviewer> reviewer(Long id) {
		return id == null ? Optional.empty() : reviewers.findById(id);
	}

	/** Saves a reviewer; {@code verified} records that Lylac-One checked the registration now. */
	@Transactional
	public MedicalReviewer saveReviewer(Long id, String name, String qualification, String registrationNo, String council,
			boolean verified, boolean active) {
		MedicalReviewer reviewer = id == null ? new MedicalReviewer()
				: reviewers.findById(id).orElseThrow(() -> new ArticleRefusedException(Reason.NOT_FOUND, "REVIEWER_NOT_FOUND",
						"Reviewer not found."));
		reviewer.setName(required(name, 120, "name"));
		reviewer.setQualification(required(qualification, 120, "qualification"));
		reviewer.setRegistrationNo(required(registrationNo, 60, "registration number"));
		reviewer.setCouncil(required(council, 120, "council"));
		if (verified && reviewer.getVerifiedAt() == null) {
			reviewer.setVerifiedAt(Instant.now());
		} else if (!verified) {
			reviewer.setVerifiedAt(null);
		}
		reviewer.setActive(active);
		if (reviewer.getCreatedAt() == null) {
			reviewer.setCreatedAt(Instant.now());
		}
		return reviewers.save(reviewer);
	}
}
