package com.lylac.erp.organisation.application;

/**
 * Published inside the activation transaction. Modules that need per-business setup (accounting
 * book and chart of accounts, number series) listen to it synchronously.
 */
public record BusinessActivatedEvent(Integer businessId) {
}
