package com.lylac.erp.accounting.infrastructure;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.accounting.domain.PostingRule;

public interface PostingRuleRepository extends JpaRepository<PostingRule, Long> {

	Optional<PostingRule> findByBusinessIdAndBookIdAndRole(Integer businessId, Long bookId, String role);

	List<PostingRule> findByBusinessIdAndBookIdOrderByRoleAsc(Integer businessId, Long bookId);
}
