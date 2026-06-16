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

    /** 规则5：training 持久化内部不外溢——只 training 包内可依赖 training.infra（外围域须经其公开接口，S4 teaching 复用范式）。 */
    @ArchTest
    static final ArchRule training_infra_not_leaked =
        classes().that().resideInAPackage("com.finlab.training.infra..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.training..");

    /** 规则6：grading 持久化内部不外溢——只 grading 包内可依赖 grading.infra。 */
    @ArchTest
    static final ArchRule grading_infra_not_leaked =
        classes().that().resideInAPackage("com.finlab.grading.infra..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.grading..");

    /** 规则7：assistant 是最外围域——核心/外围域都不得依赖它（只 assistant 自身可依赖 assistant，bootstrap 仅运行期组装无编译依赖）。 */
    @ArchTest
    static final ArchRule assistant_is_outermost =
        classes().that().resideInAPackage("com.finlab.assistant..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.assistant..");
}
