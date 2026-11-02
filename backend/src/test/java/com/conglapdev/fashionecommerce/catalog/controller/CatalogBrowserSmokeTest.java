package com.conglapdev.fashionecommerce.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.service.JwtService;
import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.repository.BrandRepository;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.service.ImageStorage;
import com.conglapdev.fashionecommerce.catalog.service.StoredImage;
import com.conglapdev.fashionecommerce.user.entity.Role;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Opt-in Chrome + real HTTP/controllers/services/JPA; isolated H2 and stubbed external providers. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.security.allowed-origins=http://localhost:45219",
        "spring.datasource.url=jdbc:h2:mem:catalog_browser;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;INIT=CREATE ALIAS IF NOT EXISTS unaccent FOR 'com.conglapdev.fashionecommerce.test.H2Functions.unaccent'",
        "logging.level.com.conglapdev.fashionecommerce=WARN", "logging.level.org.hibernate.SQL=WARN" })
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@EnabledIfSystemProperty(named = "catalog.browserSmoke", matches = "true")
class CatalogBrowserSmokeTest {
    @LocalServerPort int port;
    @Autowired CategoryRepository categories;
    @Autowired BrandRepository brands;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired JwtService jwt;
    @MockitoBean ImageStorage storage;

    @Test
    void completeCatalogWorkflowInChrome() throws Exception {
        var role = roles.findByName("ROLE_ADMIN").orElseGet(() -> roles.saveAndFlush(new Role("ROLE_ADMIN")));
        var user = new User("catalog-smoke@example.invalid", "catalog-smoke", "unused-test-only", "Admin kiểm thử", role);
        user.verifyEmail(); user = users.saveAndFlush(user);
        var parent = categories.saveAndFlush(new Category("Thời trang", "thoi-trang"));
        var child = new Category("Áo kiểm thử", "ao-kiem-thu");
        child.update("Áo kiểm thử", "ao-kiem-thu", "Mô tả danh mục", null, 17, false, parent);
        categories.saveAndFlush(child);
        brands.saveAndFlush(new Brand("HCL kiểm thử", "hcl-kiem-thu"));
        when(storage.upload(any())).thenReturn(new StoredImage(
                "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aD1sAAAAASUVORK5CYII=",
                "catalog/smoke-test"));

        var root = Path.of("..").toAbsolutePath().normalize();
        var output = root.resolve("backups/admin-catalog-refactor"); Files.createDirectories(output);
        var builder = new ProcessBuilder("node", root.resolve("scripts/admin-catalog-browser-smoke.cjs").toString());
        builder.directory(root.toFile()); builder.redirectErrorStream(true);
        builder.redirectOutput(output.resolve("browser.log").toFile());
        builder.environment().put("CATALOG_SMOKE_API", "http://localhost:" + port + "/api");
        builder.environment().put("CATALOG_SMOKE_TOKEN", jwt.issue(user));
        var process = builder.start();
        try {
            assertThat(process.waitFor(Duration.ofMinutes(3).toMillis(), TimeUnit.MILLISECONDS))
                    .as("Browser smoke completed; inspect backups/admin-catalog-refactor/browser.log").isTrue();
            assertThat(process.exitValue()).as("Chrome workflow; inspect browser.log and result.json").isZero();
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}
