package com.salesmanager.core.business.services.catalog.product.review;

import java.math.BigDecimal;
import java.util.List;

import jakarta.inject.Inject;

import org.apache.commons.lang3.Validate;
import org.springframework.stereotype.Service;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.repositories.catalog.product.review.ProductReviewRepository;
import com.salesmanager.core.business.repositories.storefront.review.ProductReviewDetailRepository;
import com.salesmanager.core.business.services.storefront.StorefrontFeatures;
import com.salesmanager.core.business.services.catalog.product.ProductService;
import com.salesmanager.core.business.services.common.generic.SalesManagerEntityServiceImpl;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.review.ProductReview;
import com.salesmanager.core.model.catalog.product.review.ProductReviewDescription;
import com.salesmanager.core.model.customer.Customer;
import com.salesmanager.core.model.reference.language.Language;

@Service("productReviewService")
public class ProductReviewServiceImpl extends
		SalesManagerEntityServiceImpl<Long, ProductReview> implements
		ProductReviewService {


	private ProductReviewRepository productReviewRepository;
	
	@Inject
	private ProductService productService;

	@Inject
	private ProductReviewDetailRepository reviewDetails;

	@Inject
	private StorefrontFeatures features;
	
	@Inject
	public ProductReviewServiceImpl(
			ProductReviewRepository productReviewRepository) {
			super(productReviewRepository);
			this.productReviewRepository = productReviewRepository;
	}

	@Override
	public List<ProductReview> getByCustomer(Customer customer) {
		return productReviewRepository.findByCustomer(customer.getId());
	}

	@Override
	public List<ProductReview> getByProduct(Product product) {
		return productReviewRepository.findByProduct(product.getId());
	}
	
	@Override
	public ProductReview getByProductAndCustomer(Long productId, Long customerId) {
		return productReviewRepository.findByProductAndCustomer(productId, customerId);
	}
	
	@Override
	public List<ProductReview> getByProduct(Product product, Language language) {
		return productReviewRepository.findByProduct(product.getId(), language.getId());
	}
	
	private void saveOrUpdate(ProductReview review) throws ServiceException {

		Validate.notNull(review,"ProductReview cannot be null");
		Validate.notNull(review.getProduct(),"ProductReview.product cannot be null");
		Validate.notNull(review.getCustomer(),"ProductReview.customer cannot be null");

		super.save(review);
		review.setProduct(recalculateRating(review.getProduct().getId()));
	}

	/**
	 * Sets the product's average and count from the reviews stored now (storefront plan R0, P9).
	 * Adding to or subtracting from the old average drifts, and a delete used to leave it unchanged.
	 */
	private Product recalculateRating(Long productId) throws ServiceException {
		Product product = productService.getById(productId);
		// With reviews on (R4), only published reviews from a delivered order count (§9.3).
		List<Double> ratings = features.reviews() ? reviewDetails.publishedRatings(productId)
				: productReviewRepository.findByProductNoCustomers(productId).stream().map(ProductReview::getReviewRating).toList();
		double average = ratings.stream().mapToDouble(Double::doubleValue).average().orElse(0);
		product.setProductReviewAvg(BigDecimal.valueOf(average));
		product.setProductReviewCount(ratings.size());
		productService.update(product);
		return product;
	}

	@Override
	public void delete(ProductReview review) throws ServiceException {
		Validate.notNull(review, "ProductReview cannot be null");
		Long productId = review.getProduct() == null ? null : review.getProduct().getId();
		super.delete(review);
		if (productId != null) {
			recalculateRating(productId);
		}
	}

	/**
	 * Changes the stored review with the same id. The argument only carries the new rating, date and
	 * text: saving it as it is would insert a second review for the same customer and product.
	 */
	@Override
	public void update(ProductReview review) throws ServiceException {

		ProductReview stored = productReviewRepository.findOne(review.getId());
		Validate.notNull(stored, "ProductReview does not exist");

		stored.setReviewRating(review.getReviewRating());
		stored.setReviewDate(review.getReviewDate());
		for (ProductReviewDescription changed : review.getDescriptions()) {
			stored.getDescriptions().stream()
					.filter(d -> d.getLanguage().getId().equals(changed.getLanguage().getId()))
					.findFirst()
					.ifPresentOrElse(d -> d.setDescription(changed.getDescription()), () -> {
						changed.setProductReview(stored);
						stored.getDescriptions().add(changed);
					});
		}
		super.save(stored);

		// from the stored rows, so the edited review is not counted twice
		recalculateRating(stored.getProduct().getId());
	}
	
	@Override
	public Product recalculate(Long productId) throws ServiceException {
		return recalculateRating(productId);
	}

	public void create(ProductReview review) throws ServiceException {
		this.saveOrUpdate(review);
	}

	/* (non-Javadoc)
	 * @see com.salesmanager.core.business.services.catalog.product.review.ProductReviewService#getByProductNoObjects(com.salesmanager.core.model.catalog.product.Product)
	 */
	@Override
	public List<ProductReview> getByProductNoCustomers(Product product) {
		return productReviewRepository.findByProductNoCustomers(product.getId());
	}


}
