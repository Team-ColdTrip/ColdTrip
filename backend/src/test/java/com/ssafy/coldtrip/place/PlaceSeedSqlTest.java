package com.ssafy.coldtrip.place;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceSeedSqlTest {
    private static final Path MYSQL = Path.of("..", "docker", "mysql");

    @Test
    void everyInitializationScriptPinsTheSessionToUtf8Mb4() throws Exception {
        List<Path> scripts = new ArrayList<>();
        scripts.add(MYSQL.resolve("init.sql"));
        try (var paths = Files.list(MYSQL.resolve("migrations"))) {
            paths.filter(path -> path.toString().endsWith(".sql")).sorted().forEach(scripts::add);
        }

        assertThat(scripts).isNotEmpty();
        for (Path script : scripts) {
            assertThat(Files.readString(script, StandardCharsets.UTF_8))
                    .as(script.toString())
                    .startsWith("SET NAMES utf8mb4;");
        }
    }

    @Test
    void repairMigrationRestoresCanonicalReviewPresetTextOnly() throws Exception {
        String script = Files.readString(MYSQL.resolve("migrations/007-repair-korean-place-seeds.sql"),
                StandardCharsets.UTF_8);

        assertThat(script).contains("SET NAMES utf8mb4;");
        assertThat(script).contains("'긴자 메디컬 내과·클리닉'");
        assertThat(script).contains("'도쿄 주오구 긴자 4초메'");
        assertThat(script).contains("title = VALUES(title)");
        assertThat(script).contains("address = VALUES(address)");
        assertThat(script).contains("User-created content is not touched");
    }
}
