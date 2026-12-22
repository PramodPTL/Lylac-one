package com.lylac.erp.common.context;

import java.util.concurrent.Callable;

import com.lylac.erp.common.error.ErpException;

/** The ERP context of the current thread. Set by the request interceptor, jobs and online-order hooks. */
public final class ErpContextHolder {

	private static final ThreadLocal<ErpContext> CURRENT = new ThreadLocal<>();

	private ErpContextHolder() {
	}

	public static ErpContext current() {
		ErpContext context = CURRENT.get();
		if (context == null) {
			throw ErpException.forbidden("No ERP context");
		}
		return context;
	}

	public static ErpContext currentOrNull() {
		return CURRENT.get();
	}

	static void set(ErpContext context) {
		CURRENT.set(context);
	}

	static void clear() {
		CURRENT.remove();
	}

	/** Runs work in another context and restores the previous one afterwards. */
	public static <T> T callAs(ErpContext context, Callable<T> work) {
		ErpContext previous = CURRENT.get();
		CURRENT.set(context);
		try {
			return work.call();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		} finally {
			if (previous == null) {
				CURRENT.remove();
			} else {
				CURRENT.set(previous);
			}
		}
	}

	public static void runAs(ErpContext context, Runnable work) {
		callAs(context, () -> {
			work.run();
			return null;
		});
	}
}
