package com.lylac.erp;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.JpaRepository;

import com.lylac.erp.common.domain.BusinessScopedEntity;
import com.lylac.erp.common.tenant.PlatformQuery;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * Module and tenant rules of the ERP code (plan V1.1, V1.4), checked on every build:
 * <ol>
 * <li>every query of a business-scoped repository takes a businessId, unless marked @PlatformQuery;</li>
 * <li>no ERP code loads a business-scoped record by id alone (findById and the like);</li>
 * <li>a module's repositories are used only inside that module.</li>
 * </ol>
 */
class ErpArchitectureTest {

	private static final JavaClasses ERP = new ClassFileImporter()
			.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages("com.lylac.erp");

	private static final Set<String> UNSCOPED_JPA_METHODS = Set.of("findById", "findAll", "findAllById",
			"getReferenceById", "getById", "getOne", "deleteById", "deleteAllById", "existsById", "count",
			"deleteAll", "deleteAllInBatch");

	@Test
	void businessScopedQueriesAlwaysTakeABusinessId() throws Exception {
		List<String> missing = new ArrayList<>();
		for (JavaClass c : ERP) {
			if (!c.isInterface() || !c.isAssignableTo(JpaRepository.class)) {
				continue;
			}
			Class<?> repository = Class.forName(c.getName());
			Class<?> entity = entityOf(repository);
			if (entity == null || !BusinessScopedEntity.class.isAssignableFrom(entity)) {
				continue;
			}
			for (Method m : repository.getDeclaredMethods()) {
				if (m.isAnnotationPresent(PlatformQuery.class) || m.isDefault() || m.isSynthetic()) {
					continue;
				}
				boolean hasBusiness = false;
				for (Parameter p : m.getParameters()) {
					hasBusiness |= p.getName().equals("businessId");
				}
				if (!hasBusiness) {
					missing.add(repository.getSimpleName() + "." + m.getName());
				}
			}
		}
		assertEquals(List.of(), missing, "queries without a business id");
	}

	@Test
	void noBusinessScopedRecordIsLoadedByIdAlone() {
		ArchCondition<JavaClass> notCallUnscoped = new ArchCondition<>("not call unscoped repository methods") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				for (JavaMethodCall call : item.getMethodCallsFromSelf()) {
					JavaClass owner = call.getTargetOwner();
					if (owner.isAssignableTo(JpaRepository.class) && UNSCOPED_JPA_METHODS.contains(call.getName())
							&& isBusinessScopedRepository(owner)) {
						events.add(SimpleConditionEvent.violated(call, call.getDescription()));
					}
				}
			}
		};
		com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes().should(notCallUnscoped).check(ERP);
	}

	@Test
	void repositoriesStayInsideTheirModule() {
		for (String module : modules()) {
			noClasses().that().resideOutsideOfPackage("com.lylac.erp." + module + "..")
					.should().dependOnClassesThat(new DescribedPredicate<JavaClass>("repositories of " + module) {
						@Override
						public boolean test(JavaClass c) {
							return c.getPackageName().equals("com.lylac.erp." + module + ".infrastructure")
									&& c.getSimpleName().endsWith("Repository");
						}
					}).allowEmptyShould(true).check(ERP);
		}
	}

	private static List<String> modules() {
		List<String> modules = new ArrayList<>();
		for (JavaClass c : ERP) {
			String p = c.getPackageName();
			if (p.endsWith(".infrastructure")) {
				String module = p.substring("com.lylac.erp.".length(), p.length() - ".infrastructure".length());
				if (!modules.contains(module)) {
					modules.add(module);
				}
			}
		}
		return modules;
	}

	private static boolean isBusinessScopedRepository(JavaClass owner) {
		try {
			Class<?> entity = entityOf(Class.forName(owner.getName()));
			return entity != null && BusinessScopedEntity.class.isAssignableFrom(entity);
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	private static Class<?> entityOf(Class<?> repository) {
		for (Type t : repository.getGenericInterfaces()) {
			if (t instanceof ParameterizedType pt && pt.getRawType() == JpaRepository.class) {
				return (Class<?>) pt.getActualTypeArguments()[0];
			}
		}
		return null;
	}
}
