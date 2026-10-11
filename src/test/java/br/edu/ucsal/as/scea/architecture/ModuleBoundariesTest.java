package br.edu.ucsal.as.scea.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Module boundaries of the modular monolith (QUA-03, RNF027, D16, D18). Keeps the code ready to
 * split each module into a service in the 2nd unit: a module only touches another through its
 * public {@code api} package, there are no cycles and the layers inside a module point one way.
 */
@AnalyzeClasses(packages = ModuleBoundariesTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ModuleBoundariesTest {

    static final String ROOT = "br.edu.ucsal.as.scea";
    private static final List<String> MODULES = List.of("academic", "identity", "spaces", "requests", "audit");

    /** A module reaches another only through its {@code api} package (D16). */
    @ArchTest
    static final ArchRule modulesOnlyUseTheApiOfOtherModules = classes().should(onlyUseOtherModulesThroughApi());

    /** No cycles between modules (RNF027). */
    @ArchTest
    static final ArchRule noCyclesBetweenModules = slices()
            .matching(ROOT + ".(*)..")
            .should().beFreeOfCycles();

    /** Spaces never depends on Requests: Requests asks Spaces, not the other way around (D18). */
    @ArchTest
    static final ArchRule spacesDoesNotDependOnRequests = noClasses()
            .that().resideInAPackage(ROOT + ".spaces..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + ".requests..");

    /** The shared kernel knows no business module. */
    @ArchTest
    static final ArchRule sharedDoesNotDependOnModules = noClasses()
            .that().resideInAPackage(ROOT + ".shared..")
            .should().dependOnClassesThat().resideInAnyPackage(moduleRoots());

    /** Persistence knows neither services nor controllers; services do not know controllers. */
    @ArchTest
    static final ArchRule persistenceIsTheLowestLayer = noClasses()
            .that().resideInAPackage("..persistence..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..controller..");

    @ArchTest
    static final ArchRule servicesDoNotUseControllers = noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat().resideInAPackage("..controller..");

    /** The public API of a module does not expose its internals. */
    @ArchTest
    static final ArchRule apiDoesNotDependOnInternals = noClasses()
            .that().resideInAPackage("..api..")
            .should().dependOnClassesThat().resideInAnyPackage("..service..", "..persistence..", "..controller..");

    private static String[] moduleRoots() {
        return MODULES.stream().map(module -> ROOT + "." + module + "..").toArray(String[]::new);
    }

    private static String moduleOf(JavaClass javaClass) {
        String name = javaClass.getPackageName();
        String prefix = ROOT + ".";
        if (!name.startsWith(prefix)) {
            return null;
        }
        String module = name.substring(prefix.length()).split("[.]")[0];
        return MODULES.contains(module) ? module : null;
    }

    private static ArchCondition<JavaClass> onlyUseOtherModulesThroughApi() {
        return new ArchCondition<>("only use other modules through their api package") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String from = moduleOf(origin);
                if (from == null) {
                    return;
                }
                origin.getDirectDependenciesFromSelf().forEach(dependency -> {
                    JavaClass target = dependency.getTargetClass();
                    String to = moduleOf(target);
                    if (to != null && !to.equals(from) && !target.getPackageName().startsWith(ROOT + "." + to + ".api")) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }
}
