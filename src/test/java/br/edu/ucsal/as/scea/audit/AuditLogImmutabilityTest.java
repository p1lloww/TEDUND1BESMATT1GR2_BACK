package br.edu.ucsal.as.scea.audit;

import br.edu.ucsal.as.scea.audit.persistence.AuditLog;
import br.edu.ucsal.as.scea.audit.persistence.AuditLogRepository;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The application has no way to change or delete an audit log (AUD-02, D08, RNF016). The database
 * refuses it too, as {@code AuditLogRepositoryTest} shows; these checks keep the code from even
 * offering it, so a new route or method that writes on the log breaks the build.
 */
class AuditLogImmutabilityTest {

    private static final JavaClasses AUDIT = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("br.edu.ucsal.as.scea.audit");

    @Test
    void theAuditModuleHasNoWriteRoute() {
        // Only GET: the logs are written by the events of the modules (AUD-01), never through HTTP.
        // The only routes of the module are the read ones of AUD-03 (GET).
        noMethods().that().areDeclaredInClassesThat().resideInAPackage("..audit..")
                .should().beAnnotatedWith(PostMapping.class)
                .orShould().beAnnotatedWith(PutMapping.class)
                .orShould().beAnnotatedWith(PatchMapping.class)
                .orShould().beAnnotatedWith(DeleteMapping.class)
                .orShould().beAnnotatedWith(RequestMapping.class)
                .because("audit logs cannot be changed or deleted by the application (D08, RNF016)")
                .allowEmptyShould(true)
                .check(AUDIT);
    }

    @Test
    void theRepositoryOnlyInsertsAndReads() {
        // The list is exact on purpose: a new read (find...) is added here together with the query;
        // anything else (delete, saveAll, update...) has no place in this repository.
        List<String> methods = Arrays.stream(AuditLogRepository.class.getMethods()).map(Method::getName)
                .distinct().toList();

        assertThat(methods).containsExactlyInAnyOrder("save", "findById", "findAll", "findEntityTypes");
    }

    @Test
    void theLogHasNoSetter() {
        List<String> setters = Arrays.stream(AuditLog.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(Method::getName)
                .filter(name -> name.startsWith("set"))
                .toList();

        assertThat(setters).isEmpty();
    }
}
