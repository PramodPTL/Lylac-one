package com.salesmanager.core.business.repositories.merchant;

import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.merchant.MerchantStore;

public interface MerchantRepository extends JpaRepository<MerchantStore, Integer>, MerchantRepositoryCustom {

	@Query("select m from MerchantStore m "
			+ "left join fetch m.parent mp"
			+ "left join fetch m.country mc "
			+ "left join fetch m.currency mcu "
			+ "left join fetch m.zone mz "
			+ "left join fetch m.defaultLanguage md "
			+ "left join fetch m.languages mls where m.code = ?1")
	MerchantStore findByCode(String code);

	@Query("select m from MerchantStore m left join fetch m.parent mp left join fetch m.country mc left join fetch m.currency mcu left join fetch m.zone mz left join fetch m.defaultLanguage md left join fetch m.languages mls where m.id = ?1")
	MerchantStore getById(int id);

	@Query("select distinct m from MerchantStore m left join fetch m.parent mp left join fetch m.country mc left join fetch m.currency mcu left join fetch m.zone mz left join fetch m.defaultLanguage md left join fetch m.languages mls where mp.code = ?1")
	List<MerchantStore> getByParent(String code);

	@Query("SELECT COUNT(m) > 0 FROM MerchantStore m WHERE m.code = :code")
	boolean existsByCode(String code);

	@Query("select count(m) > 0 from MerchantStore m where upper(m.code) = upper(?1)")
	boolean existsByCodeIgnoreCase(String code);

	/** Locks the store row until the surrounding transaction ends. No fetch joins: FOR UPDATE rejects outer joins. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from MerchantStore m where m.code = ?1")
	MerchantStore lockByCode(String code);

	@Query("select m from MerchantStore m left join fetch m.parent mp left join fetch m.country mc left join fetch m.currency mcu left join fetch m.zone mz left join fetch m.defaultLanguage md left join fetch m.languages mls where m.storeSlug = ?1")
	MerchantStore findByStoreSlug(String storeSlug);

	/** True when another store than {@code exceptId} uses the slug. Pass -1 to check every store. */
	@Query("SELECT COUNT(m) > 0 FROM MerchantStore m WHERE m.storeSlug = :storeSlug and m.id <> :exceptId")
	boolean existsByStoreSlug(String storeSlug, Integer exceptId);

	@Query("select new com.salesmanager.core.model.merchant.MerchantStore(m.id, m.code, m.storename) from MerchantStore m")
	List<MerchantStore> findAllStoreNames();

	@Query(value = "select new com.salesmanager.core.model.merchant.MerchantStore(m.id, m.code, m.storename) from MerchantStore m left join m.parent mp "
			+ "where mp.code = ?1 or m.code = ?1")
	List<MerchantStore> findAllStoreNames(String storeCode);

	@Query(value = "select new com.salesmanager.core.model.merchant.MerchantStore(m.id, m.code, m.storename) from MerchantStore m left join m.parent mp "
			+ "where mp.code in ?1 or m.code in ?1")
	List<MerchantStore> findAllStoreNames(List<String> storeCode);

	@Query("select new com.salesmanager.core.model.merchant.MerchantStore(m.id, m.code, m.storename, m.storeEmailAddress) from MerchantStore m")
	List<MerchantStore> findAllStoreCodeNameEmail();

	@Query(value = "select * from {h-schema}MERCHANT_STORE m "
			+ "where m.STORE_CODE = ?1 or ?2 is null or m.PARENT_ID = ?2", nativeQuery = true)
	List<MerchantStore> listByGroup(String storeCode, Integer id);

	@Query(value = "SELECT * FROM {h-schema}MERCHANT_STORE m WHERE m.LATITUDE IS NOT NULL AND m.LONGITUDE IS NOT NULL AND (6371 * ACOS(LEAST(1.0, GREATEST(-1.0, COS(RADIANS(?1)) * COS(RADIANS(m.LATITUDE)) * COS(RADIANS(m.LONGITUDE) - RADIANS(?2)) + SIN(RADIANS(?1)) * SIN(RADIANS(m.LATITUDE)))))) <= ?3 ORDER BY (6371 * ACOS(LEAST(1.0, GREATEST(-1.0, COS(RADIANS(?1)) * COS(RADIANS(m.LATITUDE)) * COS(RADIANS(m.LONGITUDE) - RADIANS(?2)) + SIN(RADIANS(?1)) * SIN(RADIANS(m.LATITUDE)))))) ASC", nativeQuery = true)
	// ?1 is the latitude and ?2 the longitude, as the formula uses them. The parameters were
	// declared the other way round, so callers had to swap them to get a right answer.
	List<MerchantStore> findNearbyStores(Double latitude, Double longitude, Double radiusInKm);
}
