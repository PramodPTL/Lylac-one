package com.salesmanager.shop.store.api.v1.storefront;

import java.security.Principal;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.services.user.UserService;
import com.salesmanager.core.model.user.User;
import com.salesmanager.shop.model.storefront.article.ArticleApprovalRequest;
import com.salesmanager.shop.model.storefront.article.ArticleRejectionRequest;
import com.salesmanager.shop.model.storefront.article.PersistableArticle;
import com.salesmanager.shop.model.storefront.article.PersistableMedicalReviewer;
import com.salesmanager.shop.model.storefront.article.ReadableArticle;
import com.salesmanager.shop.model.storefront.article.ReadableArticleList;
import com.salesmanager.shop.model.storefront.article.ReadableMedicalReviewer;
import com.salesmanager.shop.model.storefront.article.ReadableStaffArticle;
import com.salesmanager.shop.model.storefront.article.ReadableStaffArticleList;
import com.salesmanager.shop.store.api.exception.UnauthorizedException;
import com.salesmanager.shop.store.facade.storefront.ArticleFacade;

import io.swagger.v3.oas.annotations.Operation;

/**
 * Health articles (storefront plan R5, §11.3; ADR 0047). Public reads of Lylac-One's library, and
 * the library's editing, review and reviewers for the platform admin. Pharmacies choose library
 * articles in their ARTICLES home section and do not write their own yet (decision S7 (c)). Every
 * route answers 404 while the articles switch is off (ADR 0044).
 */
@RestController
@RequestMapping("/api/v1")
public class ArticleApi {

	private final ArticleFacade articles;
	private final UserService users;

	public ArticleApi(ArticleFacade articles, UserService users) {
		this.articles = articles;
		this.users = users;
	}

	private Long userId(HttpServletRequest request) throws ServiceException {
		Principal principal = request.getUserPrincipal();
		User user = principal == null ? null : users.getByUserName(principal.getName());
		if (user == null) {
			throw new UnauthorizedException("Sign in to continue.");
		}
		return user.getId();
	}

	// ----- public -----

	@GetMapping("/articles")
	@Operation(summary = "Published library articles, without bodies; ids picks some in that order")
	public ReadableArticleList list(@RequestParam(required = false) String category,
			@RequestParam(required = false) List<Long> ids, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "12") int count) {
		return articles.list(category, ids, page, count);
	}

	@GetMapping("/articles/{slug}")
	@Operation(summary = "A published library article; 404 unless published and reviewed within 18 months")
	public ReadableArticle article(@PathVariable String slug) {
		return articles.article(slug);
	}

	// ----- the library's editors and reviewers (SUPERADMIN, /private/platform) -----

	@GetMapping("/private/platform/articles")
	@Operation(summary = "Library articles in every status")
	public ReadableStaffArticleList library(@RequestParam(required = false) String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int count,
			HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.library(status, page, count, userId(request));
	}

	@GetMapping("/private/platform/articles/{id}")
	public ReadableStaffArticle get(@PathVariable Long id, HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.get(id, userId(request));
	}

	@PostMapping("/private/platform/articles")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Write a new library article as a draft")
	public ReadableStaffArticle create(@RequestBody PersistableArticle body, HttpServletRequest request)
			throws ServiceException {
		articles.requireOn();
		return articles.create(body, userId(request));
	}

	@PutMapping("/private/platform/articles/{id}")
	@Operation(summary = "Change an article; a published one keeps its public text until the change is approved")
	public ReadableStaffArticle update(@PathVariable Long id, @RequestBody PersistableArticle body,
			HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.update(id, body, userId(request));
	}

	@PostMapping("/private/platform/articles/{id}/submit")
	@Operation(summary = "Send a draft, or a published article's changes, to the reviewer")
	public ReadableStaffArticle submit(@PathVariable Long id, HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.submit(id, userId(request));
	}

	@PostMapping("/private/platform/articles/{id}/approve")
	@Operation(summary = "Approve with a checked reviewer; 409 when the author approves their own")
	public ReadableStaffArticle approve(@PathVariable Long id, @RequestBody ArticleApprovalRequest body,
			HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.approve(id, body.getReviewerId(), userId(request));
	}

	@PostMapping("/private/platform/articles/{id}/reject")
	@Operation(summary = "Send back to the author with a note")
	public ReadableStaffArticle reject(@PathVariable Long id, @RequestBody ArticleRejectionRequest body,
			HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.reject(id, body.getNote(), userId(request));
	}

	@PostMapping("/private/platform/articles/{id}/archive")
	public ReadableStaffArticle archive(@PathVariable Long id, HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.archive(id, userId(request));
	}

	@PostMapping("/private/platform/articles/{id}/reopen")
	public ReadableStaffArticle reopen(@PathVariable Long id, HttpServletRequest request) throws ServiceException {
		articles.requireOn();
		return articles.reopen(id, userId(request));
	}

	@GetMapping("/private/platform/reviewers")
	@Operation(summary = "Medical reviewers, with their registration numbers")
	public List<ReadableMedicalReviewer> reviewers() {
		return articles.reviewers();
	}

	@PostMapping("/private/platform/reviewers")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Add a reviewer after checking the registration")
	public ReadableMedicalReviewer addReviewer(@RequestBody PersistableMedicalReviewer body) {
		return articles.saveReviewer(null, body);
	}

	@PutMapping("/private/platform/reviewers/{id}")
	public ReadableMedicalReviewer saveReviewer(@PathVariable Long id, @RequestBody PersistableMedicalReviewer body) {
		return articles.saveReviewer(id, body);
	}
}
