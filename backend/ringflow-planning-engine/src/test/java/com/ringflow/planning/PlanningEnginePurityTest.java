package com.ringflow.planning;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

class PlanningEnginePurityTest {

    @Test
    void engine_has_no_runtime_framework_or_io_dependency() {
        var classes = new ClassFileImporter().importPackages("com.ringflow.planning");

        noClasses()
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "java.sql..",
                        "javax.sql..",
                        "org.jooq..",
                        "com.fasterxml.jackson..",
                        "java.net..",
                        "java.nio.file..")
                .check(classes);
    }
}

