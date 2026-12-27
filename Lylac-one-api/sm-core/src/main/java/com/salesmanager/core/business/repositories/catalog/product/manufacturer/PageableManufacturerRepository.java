package com.salesmanager.core.business.repositories.catalog.product.manufacturer;

import com.salesmanager.core.model.catalog.product.manufacturer.Manufacturer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.PagingAndSortingRepository;

public interface PageableManufacturerRepository extends PagingAndSortingRepository<Manufacturer, Long>,
    JpaSpecificationExecutor<Manufacturer> {

  @Query("select m from Manufacturer m left join m.descriptions md inner join m.merchantStore ms where ms.id=?1 and md.language.id=?2 and (?3 is null or md.name like %?3%) order by md.name asc, m.id asc")
  Page<Manufacturer> findByStore(Integer storeId, Integer languageId, String name, Pageable pageable);  

  @Query("select m from Manufacturer m left join m.descriptions md inner join m.merchantStore ms where ms.id=?1 and (?2 is null or md.name like %?2%) order by m.code asc, m.id asc")
  Page<Manufacturer> findByStore(Integer storeId, String name, Pageable pageable);  

  
}
