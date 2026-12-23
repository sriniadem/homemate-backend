package com.homemate;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * Module boundaries (Spring Modulith) and project rules (ArchUnit) from the architecture and Claude instructions.
 */
class ArchitectureTest {

	private static final ApplicationModules MODULES = ApplicationModules.of(HomemateBackendApplication.class);

	private static final JavaClasses CLASSES = new ClassFileImporter()
		.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
		.importPackages("com.homemate");

	@Test
	void modulesRespectTheirBoundaries() {
		MODULES.verify();
	}

	@Test
	void cryptographyOnlyInsideTheCryptoPackage() {
		noClasses().that()
			.resideOutsideOfPackage("com.homemate.security.crypto..")
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage("javax.crypto..", "software.amazon.awssdk.services.kms..",
					"software.amazon.encryption..", "com.amazonaws.encryptionsdk..")
			.because("ADR-018: all encryption goes through FieldEncryptionService")
			.check(CLASSES);
	}

	@Test
	void controllersDoNotUseRepositoriesDirectly() {
		noClasses().that()
			.areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
			.should()
			.dependOnClassesThat()
			.areAssignableTo(org.springframework.data.repository.Repository.class)
			.orShould()
			.dependOnClassesThat()
			.areAnnotatedWith(org.springframework.stereotype.Repository.class)
			.allowEmptyShould(true)
			.check(CLASSES);
	}

	@Test
	void entitiesAreNotExposedByControllers() {
		noClasses().that()
			.areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
			.should()
			.dependOnClassesThat()
			.areAnnotatedWith(jakarta.persistence.Entity.class)
			.because("JPA entities must never be exposed through REST APIs")
			.allowEmptyShould(true)
			.check(CLASSES);
	}

	@Test
	void fieldInjectionIsNotUsed() {
		noClasses().should()
			.dependOnClassesThat()
			.haveFullyQualifiedName("org.springframework.beans.factory.annotation.Autowired")
			.because("constructor-based dependency injection is required")
			.check(CLASSES);
	}
}
