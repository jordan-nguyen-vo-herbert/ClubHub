package com.clubhub.support;

import java.util.Locale;
import java.util.Set;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.ViewResolver;

// Test-only stand-ins for pages the front end hasn't built yet: templates/admin/clubs.html and admin/feedback.html
// (FR-009.2, #63), and templates/notifications.html (FR-005.2 front end).
// Until they exist, rendering those views fails, so a test of the back end would fail for a missing page instead of
// a broken controller. With @Import(MissingTemplateStubs.class) the test still checks the view name and the model,
// which is the contract in each feature's design.md. Never part of the app itself. Remove a name once its template exists.
@TestConfiguration
public class MissingTemplateStubs {
    private static final Set<String> MISSING_VIEWS = Set.of("admin/clubs", "admin/feedback", "notifications");

    @Bean
    public ViewResolver missingTemplateStubResolver() {
        return new StubResolver();
    }

    // Answers only for those views, before Thymeleaf; every other view still renders its real template
    private static class StubResolver implements ViewResolver, Ordered {
        @Override
        public View resolveViewName(String viewName, Locale locale) {
            return MISSING_VIEWS.contains(viewName) ? new EmptyHtmlView() : null;
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE + 10;
        }
    }

    // An empty HTML page, so the request completes with HTTP 200 and the model can be checked
    private static class EmptyHtmlView implements View {
        @Override
        public String getContentType() {
            return "text/html";
        }

        @Override
        public void render(java.util.Map<String, ?> model, jakarta.servlet.http.HttpServletRequest request,
                jakarta.servlet.http.HttpServletResponse response) {
            response.setContentType(getContentType());
        }
    }
}
