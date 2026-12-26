package com.salesmanager.core.business.exception;

/** An article step the rules refuse (storefront plan R5, §9.4). */
public class ArticleRefusedException extends StorefrontRuleException {

	private static final long serialVersionUID = 1L;

	public ArticleRefusedException(Reason reason, String errorCode, String message) {
		super(reason, errorCode, message);
	}
}
