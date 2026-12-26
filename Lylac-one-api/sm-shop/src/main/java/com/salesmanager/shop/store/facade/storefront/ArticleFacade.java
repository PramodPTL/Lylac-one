package com.salesmanager.shop.store.facade.storefront;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import com.salesmanager.core.business.exception.ArticleRefusedException;
import com.salesmanager.core.business.exception.StorefrontRuleException.Reason;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.storefront.article.ArticleBlocks;
import com.salesmanager.core.business.services.storefront.article.ArticleService;
import com.salesmanager.core.model.storefront.article.Article;
import com.salesmanager.core.model.storefront.article.MedicalReviewer;
import com.salesmanager.shop.model.storefront.article.PersistableArticle;
import com.salesmanager.shop.model.storefront.article.PersistableMedicalReviewer;
import com.salesmanager.shop.model.storefront.article.ReadableArticle;
import com.salesmanager.shop.model.storefront.article.ReadableArticleCard;
import com.salesmanager.shop.model.storefront.article.ReadableArticleList;
import com.salesmanager.shop.model.storefront.article.ReadableArticleReviewer;
import com.salesmanager.shop.model.storefront.article.ReadableMedicalReviewer;
import com.salesmanager.shop.model.storefront.article.ReadableStaffArticle;
import com.salesmanager.shop.model.storefront.article.ReadableStaffArticleList;
import com.salesmanager.shop.store.api.exception.FeatureOffException;

/**
 * Health articles for the API (storefront plan R5, §9.4 and §11; ADR 0047). The public sees
 * published library articles that are not overdue for review, with the reviewer's name and
 * qualification only. Everything answers 404 while the articles switch is off (ADR 0044).
 */
@Component
public class ArticleFacade {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.of("Asia/Kolkata"));
	public static final String LIBRARY_PATH = "/health/";

	private final ArticleService articles;
	private final StorefrontFeatures features;

	public ArticleFacade(ArticleService articles, StorefrontFeatures features) {
		this.articles = articles;
		this.features = features;
	}

	public void requireOn() {
		if (!features.articles()) {
			throw new FeatureOffException();
		}
	}

	private static String day(Instant instant) {
		return instant == null ? null : DAY.format(instant);
	}

	private Map<Long, MedicalReviewer> reviewersOf(List<Article> list) {
		return articles.reviewers().stream().collect(Collectors.toMap(MedicalReviewer::getId, Function.identity()));
	}

	private static ReadableArticleReviewer publicReviewer(MedicalReviewer reviewer) {
		if (reviewer == null) {
			return null;
		}
		ReadableArticleReviewer view = new ReadableArticleReviewer();
		view.setName(reviewer.getName());
		view.setQualification(reviewer.getQualification());
		return view;
	}

	private static ReadableArticleCard card(Article article, MedicalReviewer reviewer) {
		ReadableArticleCard card = new ReadableArticleCard();
		card.setId(article.getId());
		card.setSlug(article.getSlug());
		card.setTitle(article.getTitle());
		card.setSummary(article.getSummary());
		card.setCategory(article.getCategory());
		card.setCover(article.getCoverImage());
		card.setReadingMinutes(ArticleBlocks.readingMinutes(article.getBlocks()));
		card.setReviewer(publicReviewer(reviewer));
		card.setPublishedAt(day(article.getPublishedAt()));
		card.setCanonicalPath(LIBRARY_PATH + article.getSlug());
		return card;
	}

	// ----- public -----

	public ReadableArticleList list(String category, List<Long> ids, int page, int count) {
		requireOn();
		ReadableArticleList list = new ReadableArticleList();
		if (ids != null && !ids.isEmpty()) {
			List<Article> found = articles.liveByIds(ids.stream().limit(12).toList());
			Map<Long, MedicalReviewer> reviewers = reviewersOf(found);
			found.forEach(a -> list.getArticles().add(card(a, reviewers.get(a.getReviewerId()))));
			list.setRecordsTotal(found.size());
			list.setTotalPages(1);
			return list;
		}
		Page<Article> found = articles.live(category, page, count);
		Map<Long, MedicalReviewer> reviewers = reviewersOf(found.getContent());
		found.forEach(a -> list.getArticles().add(card(a, reviewers.get(a.getReviewerId()))));
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		return list;
	}

	public ReadableArticle article(String slug) {
		requireOn();
		Article article = articles.live(slug == null ? "" : slug.trim().toLowerCase())
				.orElseThrow(() -> new ArticleRefusedException(Reason.NOT_FOUND, "ARTICLE_NOT_FOUND", "Article not found."));
		Map<Long, MedicalReviewer> reviewers = reviewersOf(List.of(article));
		ReadableArticle view = new ReadableArticle();
		view.setId(article.getId());
		view.setSlug(article.getSlug());
		view.setTitle(article.getTitle());
		view.setSummary(article.getSummary());
		view.setCategory(article.getCategory());
		view.setCover(article.getCoverImage());
		view.setBlocks(ArticleBlocks.read(article.getBlocks()));
		view.setAuthor(article.getAuthorName());
		view.setReviewer(publicReviewer(reviewers.get(article.getReviewerId())));
		view.setPublishedAt(day(article.getPublishedAt()));
		view.setReviewedAt(day(article.getReviewedAt()));
		view.setReadingMinutes(ArticleBlocks.readingMinutes(article.getBlocks()));
		view.setCanonicalPath(LIBRARY_PATH + article.getSlug());
		view.setMetaTitle(article.getMetaTitle());
		view.setMetaDescription(article.getMetaDescription());
		articles.live(article.getCategory(), 0, 4).getContent().stream()
				.filter(other -> !other.getId().equals(article.getId())).limit(3)
				.forEach(other -> view.getRelated().add(card(other, reviewers.get(other.getReviewerId()))));
		return view;
	}

	/** Whether every id is a live library article, for the ARTICLES home section. */
	public boolean allLive(List<Long> ids) {
		return articles.allLive(ids);
	}

	// ----- the library's editors (platform) -----

	private static ArticleService.Draft draft(PersistableArticle body) {
		return new ArticleService.Draft(body.getSlug(), body.getTitle(), body.getSummary(), body.getCategory(),
				body.getCover(), body.getBlocks(), body.getAuthor(), body.getMetaTitle(), body.getMetaDescription());
	}

	private ReadableStaffArticle staff(Article article, Long userId) {
		ReadableStaffArticle view = new ReadableStaffArticle();
		view.setId(article.getId());
		view.setSlug(article.getSlug());
		view.setStatus(article.getStatus().name());
		view.setTitle(article.getTitle());
		view.setSummary(article.getSummary());
		view.setCategory(article.getCategory());
		view.setCover(article.getCoverImage());
		view.setBlocks(ArticleBlocks.read(article.getBlocks()));
		view.setAuthor(article.getAuthorName());
		view.setReviewerId(article.getReviewerId());
		articles.reviewer(article.getReviewerId()).ifPresent(r -> view.setReviewerName(r.getName()));
		view.setReviewedAt(day(article.getReviewedAt()));
		view.setPublishedAt(day(article.getPublishedAt()));
		view.setUpdatedAt(day(article.getUpdatedAt()));
		Instant now = Instant.now();
		boolean published = article.getStatus() == Article.Status.PUBLISHED && article.getReviewedAt() != null;
		view.setDueForReview(published && article.getReviewedAt().isBefore(now.minus(ArticleService.DUE)));
		view.setHidden(published && !article.getReviewedAt().isAfter(ArticleService.liveSince(now)));
		view.setDraftStatus(article.getDraftStatus() == null ? null : article.getDraftStatus().name());
		view.setDraftTitle(article.getDraftTitle());
		view.setDraftSummary(article.getDraftSummary());
		view.setDraftBlocks(article.getDraftBlocks() == null ? null : ArticleBlocks.read(article.getDraftBlocks()));
		view.setReviewNote(article.getReviewNote());
		view.setMetaTitle(article.getMetaTitle());
		view.setMetaDescription(article.getMetaDescription());
		view.setMine(userId != null && userId.equals(article.getCreatedBy()));
		return view;
	}

	private static Article.Status status(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return Article.Status.valueOf(value.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			throw new ArticleRefusedException(Reason.INVALID, "ARTICLE_STATUS", "Unknown article status.");
		}
	}

	public ReadableStaffArticleList library(String status, int page, int count, Long userId) {
		requireOn();
		Page<Article> found = articles.library(status(status), page, count);
		ReadableStaffArticleList list = new ReadableStaffArticleList();
		found.forEach(a -> list.getArticles().add(staff(a, userId)));
		list.setRecordsTotal(found.getTotalElements());
		list.setTotalPages(found.getTotalPages());
		return list;
	}

	public ReadableStaffArticle get(Long id, Long userId) {
		requireOn();
		return staff(articles.libraryArticle(id), userId);
	}

	public ReadableStaffArticle create(PersistableArticle body, Long userId) {
		requireOn();
		return staff(articles.create(draft(body), userId), userId);
	}

	public ReadableStaffArticle update(Long id, PersistableArticle body, Long userId) {
		requireOn();
		return staff(articles.update(id, draft(body)), userId);
	}

	public ReadableStaffArticle submit(Long id, Long userId) {
		requireOn();
		return staff(articles.submit(id), userId);
	}

	public ReadableStaffArticle approve(Long id, Long reviewerId, Long userId) {
		requireOn();
		return staff(articles.approve(id, reviewerId, userId), userId);
	}

	public ReadableStaffArticle reject(Long id, String note, Long userId) {
		requireOn();
		return staff(articles.reject(id, note), userId);
	}

	public ReadableStaffArticle archive(Long id, Long userId) {
		requireOn();
		return staff(articles.archive(id), userId);
	}

	public ReadableStaffArticle reopen(Long id, Long userId) {
		requireOn();
		return staff(articles.reopen(id), userId);
	}

	// ----- reviewers (platform) -----

	private static ReadableMedicalReviewer reviewer(MedicalReviewer reviewer) {
		ReadableMedicalReviewer view = new ReadableMedicalReviewer();
		view.setId(reviewer.getId());
		view.setName(reviewer.getName());
		view.setQualification(reviewer.getQualification());
		view.setRegistrationNo(reviewer.getRegistrationNo());
		view.setCouncil(reviewer.getCouncil());
		view.setVerified(reviewer.getVerifiedAt() != null);
		view.setVerifiedAt(day(reviewer.getVerifiedAt()));
		view.setActive(reviewer.isActive());
		return view;
	}

	public List<ReadableMedicalReviewer> reviewers() {
		requireOn();
		return articles.reviewers().stream().map(ArticleFacade::reviewer).toList();
	}

	public ReadableMedicalReviewer saveReviewer(Long id, PersistableMedicalReviewer body) {
		requireOn();
		return reviewer(articles.saveReviewer(id, body.getName(), body.getQualification(), body.getRegistrationNo(),
				body.getCouncil(), body.isVerified(), body.isActive()));
	}
}
