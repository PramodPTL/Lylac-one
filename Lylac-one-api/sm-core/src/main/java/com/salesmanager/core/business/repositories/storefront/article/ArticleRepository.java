package com.salesmanager.core.business.repositories.storefront.article;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.storefront.article.Article;

public interface ArticleRepository extends JpaRepository<Article, Long> {

	/** A published library article that is not overdue for review. */
	@Query("select a from Article a where a.merchantId is null and a.slug = ?1"
			+ " and a.status = com.salesmanager.core.model.storefront.article.Article.Status.PUBLISHED and a.reviewedAt > ?2")
	Optional<Article> findLive(String slug, Instant reviewedAfter);

	@Query("select a from Article a where a.merchantId is null"
			+ " and a.status = com.salesmanager.core.model.storefront.article.Article.Status.PUBLISHED and a.reviewedAt > ?1"
			+ " order by a.publishedAt desc")
	Page<Article> findLive(Instant reviewedAfter, Pageable page);

	@Query("select a from Article a where a.merchantId is null and a.category = ?1"
			+ " and a.status = com.salesmanager.core.model.storefront.article.Article.Status.PUBLISHED and a.reviewedAt > ?2"
			+ " order by a.publishedAt desc")
	Page<Article> findLiveInCategory(String category, Instant reviewedAfter, Pageable page);

	@Query("select a from Article a where a.merchantId is null and a.id in ?1"
			+ " and a.status = com.salesmanager.core.model.storefront.article.Article.Status.PUBLISHED and a.reviewedAt > ?2")
	List<Article> findLiveByIds(Collection<Long> ids, Instant reviewedAfter);

	Optional<Article> findByMerchantIdIsNullAndSlug(String slug);

	Page<Article> findByMerchantIdIsNullOrderByUpdatedAtDesc(Pageable page);

	Page<Article> findByMerchantIdIsNullAndStatusOrderByUpdatedAtDesc(Article.Status status, Pageable page);
}
