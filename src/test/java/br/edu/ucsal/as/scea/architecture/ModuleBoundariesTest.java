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
import java.util.Map;
import java.util.Set;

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

    /**
     * Dependencies allowed between modules, as listed in the README (D15, D16, D18, D26). Any other one
     * is refused even through the api: to say that something happened, a module publishes an event.
     */
    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "academic", Set.of("identity"),
            "identity", Set.of(),
            "spaces", Set.of("academic"),
            "requests", Set.of("spaces", "academic"),
            "audit", Set.of());

    /** A module reaches another only through its {@code api} package (D16). */
    @ArchTest
    static final ArchRule modulesOnlyUseTheApiOfOtherModules = classes().should(onlyUseOtherModulesThroughApi());

    /** A module depends only on the modules the README allows (D16), e.g. never spaces → identity. */
    @ArchTest
    static final ArchRule modulesOnlyDependOnTheAllowedModules = classes().should(onlyDependOnAllowedModules());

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

    /** The {@code api} package of the module or a subpackage of it, never e.g. {@code apiinternal}. */
    private static boolean isApiPackage(String packageName, String module) {
        String api = ROOT + "." + module + ".api";
        return packageName.equals(api) || packageName.startsWith(api + ".");
    }

    private static ArchCondition<JavaClass> onlyDependOnAllowedModules() {
        return new ArchCondition<>("only depend on the modules allowed by the README") {
            @Override
            public void check(JavaClass origin, ConditionEvents events) {
                String from = moduleOf(origin);
                if (from == null) {
                    return;
                }
                origin.getDirectDependenciesFromSelf().forEach(dependency -> {
                    String to = moduleOf(dependency.getTargetClass());
                    if (to != null && !to.equals(from) && !ALLOWED.get(from).contains(to)) {
                        events.add(SimpleConditionEvent.violated(dependency,
                                from + " -> " + to + " is not allowed: " + dependency.getDescription()));
                    }
                });
            }
        };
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
                    if (to != null && !to.equals(from) && !isApiPackage(target.getPackageName(), to)) {
                        events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
                    }
                });
            }
        };
    }
}
