package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.jooq.codegen.GenerationTool;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.ForcedType;
import org.jooq.meta.jaxb.Generate;
import org.jooq.meta.jaxb.Generator;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.Target;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JooqCodegenIT extends AbstractPostgresIT {

  private static final Path COMMITTED = Path.of("src/generated/jooq");
  private static final String PACKAGE = "me.t0fig.fintracker.jooq";

  @Test
  void theGeneratedClassesMatchTheMigratedSchema(@TempDir Path generated) throws Exception {
    GenerationTool.generate(configuration(generated));

    if (Boolean.getBoolean("fintracker.updateJooq")) {
      replace(COMMITTED, generated);
    }

    assertThat(files(COMMITTED))
        .as("backend/src/generated/jooq is stale; rerun with -PupdateJooq and commit it")
        .isEqualTo(files(generated));
  }

  private static Configuration configuration(Path target) {
    return new Configuration()
        .withJdbc(
            new Jdbc()
                .withUrl(POSTGRES.getJdbcUrl())
                .withUser(POSTGRES.getUsername())
                .withPassword(POSTGRES.getPassword()))
        .withGenerator(
            new Generator()
                .withDatabase(
                    new Database()
                        .withName("org.jooq.meta.postgres.PostgresDatabase")
                        .withInputSchema("public")
                        .withOutputSchemaToDefault(true)
                        .withExcludes("flyway_schema_history")
                        .withForcedTypes(
                            enumType(
                                "me.t0fig.fintracker.model.TransactionType",
                                "(transactions|repetitions)\\.type"),
                            enumType("me.t0fig.fintracker.model.CategoryKind", "categories\\.kind"),
                            enumType(
                                "me.t0fig.fintracker.model.CategoryColor", "categories\\.color")))
                .withGenerate(
                    new Generate()
                        .withJavaTimeTypes(true)
                        .withRecords(true)
                        .withPojos(false)
                        .withDaos(false)
                        .withGeneratedAnnotation(false)
                        .withSequences(true))
                .withTarget(
                    new Target()
                        .withPackageName(PACKAGE)
                        .withDirectory(target.toString())
                        .withClean(true)));
  }

  private static ForcedType enumType(String enumClass, String columns) {
    return new ForcedType()
        .withUserType(enumClass)
        .withEnumConverter(true)
        .withIncludeExpression(columns);
  }

  private static Map<String, String> files(Path root) throws IOException {
    Map<String, String> contents = new TreeMap<>();
    if (!Files.isDirectory(root)) {
      return contents;
    }
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path : paths.filter(Files::isRegularFile).toList()) {
        contents.put(root.relativize(path).toString(), Files.readString(path));
      }
    }
    return contents;
  }

  private static void replace(Path committed, Path generated) throws IOException {
    if (Files.isDirectory(committed)) {
      try (Stream<Path> paths = Files.walk(committed)) {
        for (Path path : paths.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList()) {
          Files.delete(path);
        }
      }
    }
    try (Stream<Path> paths = Files.walk(generated)) {
      for (Path path : paths.toList()) {
        Path copy = committed.resolve(generated.relativize(path).toString());
        if (Files.isDirectory(path)) {
          Files.createDirectories(copy);
        } else {
          Files.copy(path, copy);
        }
      }
    }
  }
}
