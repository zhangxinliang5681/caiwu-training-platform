package com.finlab.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** 模块边界守门（依据 docs/module-map.md 第 3 节）。 */
@AnalyzeClasses(packages = "com.finlab", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    /** 规则1：模块间无环。 */
    @ArchTest
    static final ArchRule no_cycles =
        slices().matching("com.finlab.(*)..").should().beFreeOfCycles();

    /** 规则4：common 纯净，不得依赖任何业务模块。 */
    @ArchTest
    static final ArchRule common_is_independent =
        noClasses().that().resideInAPackage("com.finlab.common..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("com.finlab.accounting..", "com.finlab.iam..",
                "com.finlab.grading..", "com.finlab.tax..",
                "com.finlab.training..", "com.finlab.teaching..");

    /** 规则2：核算引擎实现不外溢——只有 accounting 包内可依赖 accounting.core。 */
    @ArchTest
    static final ArchRule core_not_leaked =
        classes().that().resideInAPackage("com.finlab.accounting.core..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.accounting..");

    /** 规则3：核心不认识外围域——accounting 不得依赖 tax/training/grading/teaching/iam。 */
    @ArchTest
    static final ArchRule core_does_not_depend_outward =
        noClasses().that().resideInAPackage("com.finlab.accounting..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("com.finlab.tax..", "com.finlab.training..",
                "com.finlab.grading..", "com.finlab.teaching..", "com.finlab.iam..");
}
