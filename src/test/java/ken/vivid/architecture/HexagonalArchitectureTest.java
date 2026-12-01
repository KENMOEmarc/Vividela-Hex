package ken.vivid.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "ken.vivid", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    @ArchTest
    static final ArchRule domain_must_not_depend_on_adapters_or_frameworks =
            noClasses().that().resideInAPackage("ken.vivid.domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "ken.vivid.adapter..", "ken.vivid.application..",
                            "org.springframework..", "jakarta.persistence..");

    @ArchTest
    static final ArchRule application_must_not_depend_on_adapters_or_frameworks =
            noClasses().that().resideInAPackage("ken.vivid.application..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "ken.vivid.adapter..", "org.springframework..", "jakarta.persistence..");
}
