package cm.josias.payment.adapter.persistence.jpa.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.eclipse.persistence.annotations.AdditionalCriteria;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.data.jpa.repository.Query;

class SoftDeleteQueryCoverageTest {

  private static final String ROOT_PACKAGE = "cm.josias.payment";
  private static final String REPOSITORY_PACKAGE =
      ROOT_PACKAGE + ".adapter.persistence.jpa.outbound";
  private static final String CLASS_SUFFIX = ".class";
  private static final String REPOSITORY_PATTERN =
      "classpath*:" + REPOSITORY_PACKAGE.replace('.', '/') + "/*SpringRepository" + CLASS_SUFFIX;
  private static final String ENTITY_PATTERN =
      "classpath*:" + ROOT_PACKAGE.replace('.', '/') + "/**/*" + CLASS_SUFFIX;
  private static final String SOFT_DELETE_PREDICATE = "deleted";

  /**
   * Explicitly allowlisted immutable append-only JPA entities (e.g. audit log or status history
   * tables that must never be soft-deleted). Keep empty unless explicitly justified by ADR.
   */
  private static final Set<String> IMMUTABLE_APPEND_ONLY_ENTITIES = Set.of();

  /**
   * Explicitly allowlisted native queries targeting immutable append-only tables. Keep empty unless
   * explicitly justified by ADR.
   */
  private static final Set<String> IMMUTABLE_APPEND_ONLY_NATIVE_QUERIES = Set.of();

  @Test
  void everyEntityInheritsTheSoftDeleteCriteria() throws Exception {
    List<Class<?>> entities = new ArrayList<>();
    List<String> violations = new ArrayList<>();
    for (Resource resource : classpathResources(ENTITY_PATTERN)) {
      Class<?> candidate = load(qualifiedName(resource));
      if (!candidate.isAnnotationPresent(jakarta.persistence.Entity.class)) {
        continue;
      }
      entities.add(candidate);
      if (IMMUTABLE_APPEND_ONLY_ENTITIES.contains(candidate.getName())) {
        continue;
      }
      if (!hasAdditionalCriteria(candidate)) {
        violations.add(candidate.getName());
      }
    }

    assertThat(entities).as("no @Entity was found, the scan is broken").isNotEmpty();
    assertThat(violations)
        .as(
            """
            %d entity/entities do not inherit EclipseLink's @AdditionalCriteria.

            Kapita enforces soft delete with @AdditionalCriteria("this.deleted = false") on
            SoftDeleteJpaEntity. EclipseLink appends that criterion to every JPQL, Criteria and
            derived query, so any entity that does not extend that base class silently returns its
            deleted=true rows. Make the entity extend SoftDeleteJpaEntity, declare an explicit
            @AdditionalCriteria on it, or allowlist it strictly as an immutable append-only table.
            """,
            violations.size())
        .isEmpty();
  }

  @Test
  void everyNativeQueryFiltersSoftDeletedRowsExplicitly() throws Exception {
    List<String> violations = new ArrayList<>();
    int nativeQueries = 0;
    for (Class<?> repository :
        classpathResources(REPOSITORY_PATTERN).stream()
            .map(SoftDeleteQueryCoverageTest::qualifiedName)
            .map(SoftDeleteQueryCoverageTest::load)
            .toList()) {
      for (Method method : repository.getDeclaredMethods()) {
        Query query = method.getAnnotation(Query.class);
        if (query == null || !query.nativeQuery()) {
          continue;
        }
        String signature = repository.getSimpleName() + "#" + method.getName();
        if (IMMUTABLE_APPEND_ONLY_NATIVE_QUERIES.contains(signature)) {
          continue;
        }
        nativeQueries++;
        if (!query.value().toLowerCase(Locale.ROOT).contains(SOFT_DELETE_PREDICATE)) {
          violations.add(signature);
        }
      }
    }

    assertThat(violations)
        .as(
            """
            %d of the %d native queries do not filter soft-deleted rows.

            @AdditionalCriteria only applies to queries EclipseLink builds itself, so a native
            query has to carry its own predicate on the deleted column, for example
            "AND c_deleted = false".
            """,
            violations.size(), nativeQueries)
        .isEmpty();
  }

  private static boolean hasAdditionalCriteria(Class<?> entity) {
    for (Class<?> current = entity; current != null; current = current.getSuperclass()) {
      if (current.isAnnotationPresent(AdditionalCriteria.class)) {
        return true;
      }
    }
    return false;
  }

  private static List<Resource> classpathResources(String pattern) throws IOException {
    return List.of(new PathMatchingResourcePatternResolver().getResources(pattern));
  }

  private static String qualifiedName(Resource resource) {
    String filename = resource.getFilename();
    if (filename == null) {
      throw new IllegalStateException("A class file was resolved without a filename: " + resource);
    }
    String path;
    try {
      path = resource.getURL().getPath();
    } catch (IOException exception) {
      throw new IllegalStateException("Unable to resolve the location of " + resource, exception);
    }
    int root = path.indexOf(ROOT_PACKAGE.replace('.', '/'));
    if (root < 0) {
      throw new IllegalStateException("Unable to locate " + ROOT_PACKAGE + " in " + path);
    }
    return path.substring(root, path.length() - CLASS_SUFFIX.length());
  }

  private static Class<?> load(String className) {
    try {
      return Class.forName(
          className.replace('/', '.'), false, Thread.currentThread().getContextClassLoader());
    } catch (ClassNotFoundException exception) {
      throw new IllegalStateException("Unable to load " + className, exception);
    }
  }
}
