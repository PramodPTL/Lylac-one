package com.salesmanager.core.business.repositories.user;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.salesmanager.core.model.user.User;

public interface UserRepository extends JpaRepository<User, Long>, UserRepositoryCustom {

	// Groups only: fetching their permissions too gave each group once per permission in the
	// user's groups list, and a save in the same session wrote those copies to USER_GROUP.
	// Permissions are read with PermissionService.getPermissions.
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where u.adminName = ?1")
	User findByUserName(String userName);

	@Query("select count(u) > 0 from User u where lower(u.adminName) = lower(?1)")
	boolean existsByUserNameIgnoreCase(String userName);

	@Query("select count(u) > 0 from User u where lower(u.adminName) = lower(?1) and u.id <> ?2")
	boolean existsByUserNameIgnoreCaseExcept(String userName, Long exceptUserId);
	
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where u.id = ?1 and um.code = ?2")
	User findByUserId(Long userId, String storeCode);
	
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where u.adminName= ?1 and um.code = ?2")
	User findByUserName(String userName, String storeCode);

	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where u.id = ?1")
	User findOne(Long id);
	
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul order by u.id")
	List<User> findAll();
	
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where um.id = ?1 order by u.id")
	List<User> findByStore(Integer storeId);
	
	@Query("select distinct u from User as u left join fetch u.groups ug join fetch u.merchantStore um left join fetch u.defaultLanguage ul where u.id= ?1 and um.code = ?2")
	User findByUserAndStore(Long userId, String storeCode);

	@Query("select distinct u from User as u "
			+ "left join fetch u.groups ug "
			+ "join fetch u.merchantStore um "
			+ "left join fetch u.defaultLanguage ul "
			+ "where u.credentialsResetRequest.credentialsRequest = ?1 and um.code = ?2 ")
	User findByResetPasswordToken(String token, String store);
}
