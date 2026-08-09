package com.ringflow;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ArchitectureTest {

    @Test
    void modulith_boundaries_are_valid() {
        ApplicationModules.of(RingflowApplication.class).verify();
    }

    @Test
    void shared_kernel_does_not_depend_on_business_or_adapters() {
        var classesToCheck = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.ringflow");

        classes()
                .that()
                .resideInAPackage("..sharedkernel..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "com.ringflow.sharedkernel..")
                .check(classesToCheck);
    }
}
