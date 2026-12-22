package com.lylac.erp.payments.application;

import com.lylac.erp.payments.domain.Expense;

/**
 * The approval hook of plan V7.5: an expense this says needs approval waits, unposted, until someone
 * with the expenses permission approves it. The default policy approves everything at once.
 */
public interface ExpenseApprovalPolicy {

	boolean needsApproval(Expense expense);
}
