package com.salesmanager.core.business.services.reference.init;

import com.salesmanager.core.business.exception.ServiceException;

public interface InitializationDatabase {
	
	boolean isEmpty();
	
	void populate(String name) throws ServiceException;

	/**
	 * Adds the integration modules (payment, shipping, ...) listed in
	 * reference/integrationmodules.json that an existing database does not have yet, such as a
	 * payment module added in a later release. Existing modules are left as they are.
	 *
	 * @return the codes of the modules added
	 */
	java.util.List<String> addMissingModules() throws ServiceException;

}
