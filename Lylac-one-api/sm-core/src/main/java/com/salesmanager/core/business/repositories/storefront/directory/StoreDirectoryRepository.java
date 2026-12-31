package com.salesmanager.core.business.repositories.storefront.directory;

import java.util.Date;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.merchant.MerchantStore;
import com.salesmanager.core.model.storefront.directory.StoreDirectoryListing;

/**
 * The pharmacies that agreed to be listed, and their products (brand site plan, modules 6.1, 6.2
 * and 8.1). Every query here starts from {@link #LISTED}: a pharmacy that did not agree, or that is
 * hidden or closed, is never read.
 */
public interface StoreDirectoryRepository extends JpaRepository<StoreDirectoryListing, Integer> {

	/** Agreed, active (StoreAvailability) and with an address of its own. */
	String LISTED = " exists (select 1 from StoreDirectoryListing l where l.merchantId = m.id) and m.deletedAt is null"
			+ " and (m.status is null or trim(m.status) = '' or upper(trim(m.status)) = 'ACTIVE') and m.storeSlug is not null ";

	/**
	 * Published now, and known to be sold without a prescription (PromotionGuard.isPromotable): these
	 * pages belong to Lylac-One, which promotes no prescription medicine.
	 */
	String SHOWN = LISTED + " and p.available = true and p.dateAvailable <= :now"
			+ " and exists (select 1 from PharmacyProduct ph where ph.product = p and ph.prescriptionRequired = false"
			+ " and (ph.drugSchedule is null or trim(ph.drugSchedule) = '' or upper(trim(ph.drugSchedule)) = 'OTC'))"
			+ " and exists (select 1 from ProductDescription d where d.product = p and lower(d.name) like :name escape '!') ";

	String IN_CITY = LISTED + " and (:city = '' or lower(trim(m.storecity)) = :city) and lower(m.storename) like :name escape '!' ";

	@Query(value = "select p.id from Product p join p.merchantStore m join p.descriptions pd where " + SHOWN
			+ " group by p.id order by min(lower(pd.name)), p.id",
			countQuery = "select count(p) from Product p join p.merchantStore m where " + SHOWN)
	Page<Long> productsByName(String name, Date now, Pageable page);

	@Query(value = "select p.id from Product p join p.merchantStore m where " + SHOWN + " order by p.id desc",
			countQuery = "select count(p) from Product p join p.merchantStore m where " + SHOWN)
	Page<Long> newestProducts(String name, Date now, Pageable page);

	@Query(value = "select m from MerchantStore m where " + IN_CITY + " order by lower(m.storename), m.id",
			countQuery = "select count(m) from MerchantStore m where " + IN_CITY)
	Page<MerchantStore> stores(String city, String name, Pageable page);

	/** Each city with listed pharmacies, and how many it has. */
	@Query("select min(trim(m.storecity)), count(m) from MerchantStore m where " + LISTED
			+ " and trim(m.storecity) <> '' group by lower(trim(m.storecity)) order by lower(trim(m.storecity))")
	List<Object[]> cities();
}
