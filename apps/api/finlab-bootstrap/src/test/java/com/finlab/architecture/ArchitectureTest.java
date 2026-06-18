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
                "com.finlab.training..", "com.finlab.teaching..", "com.finlab.analysis..");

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

    /** 规则8：tax 是外围域——核心/他域都不得依赖它（只 tax 自身 + 编排器 com.finlab.capstone / com.finlab.assignment 可依赖；缴款过账经 accounting-api 公开接口；bootstrap 仅运行期组装）。
     *  S8b-2 放宽 capstone / S11-1 放宽 assignment：经 TaxService 公开接口读增值税得分（合成综合成绩 / 域作业成绩册），只调公开接口、不碰 tax.infra/domain。 */
    @ArchTest
    static final ArchRule tax_is_outermost =
        classes().that().resideInAPackage("com.finlab.tax..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.tax..", "com.finlab.capstone..", "com.finlab.assignment..");

    /** 规则9：analysis 是外围域——核心/他域都不得依赖它（只 analysis 自身 + 综合实训编排器 com.finlab.capstone 可依赖；S8a 仅依赖 finlab-common，bootstrap 仅运行期组装）。
     *  S8b-2 放宽：capstone 经 FinancialAnalysisService 公开接口读财务分析环节得分合成综合成绩（只调公开接口，不碰 analysis.infra/domain）。 */
    @ArchTest
    static final ArchRule analysis_is_outermost =
        classes().that().resideInAPackage("com.finlab.analysis..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.analysis..", "com.finlab.capstone..");

    /** 规则10：capstone（综合实训编排器，居 bootstrap）是最外围——无人可依赖它（只 capstone 自身）。它只调各域公开接口编排，不被任何域反向依赖。
     *  S8b-2：capstone 依赖 teaching/grading/tax/analysis/accounting-api 的公开接口编排联动判分，不碰任一域 infra/domain/core。 */
    @ArchTest
    static final ArchRule capstone_is_outermost =
        classes().that().resideInAPackage("com.finlab.capstone..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.capstone..");

    /** 规则11：assignment（教学组织闭环编排器，居 bootstrap）是最外围——无人可依赖它（只 assignment 自身）。
     *  S11：assignment 依赖 accounting-api(建账) + tax 等域的公开接口编排「发布→指派→判分→成绩并轨」，不碰任一域 infra/domain/core，且不改 training 内核。 */
    @ArchTest
    static final ArchRule assignment_is_outermost =
        classes().that().resideInAPackage("com.finlab.assignment..")
            .should().onlyHaveDependentClassesThat()
            .resideInAnyPackage("com.finlab.assignment..");
}
