package com.salesmanager.core.model.storefront.review;

/**
 * Where a review stands (storefront plan §9.3, decision S5). PUBLISHED shows at once; REPORTED is
 * hidden after three customer reports until Lylac-One decides; HIDDEN was hidden by Lylac-One.
 * Only PUBLISHED reviews show and count in an average.
 */
public enum ReviewStatus {
	PUBLISHED, REPORTED, HIDDEN
}
